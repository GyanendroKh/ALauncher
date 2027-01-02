package com.gyanendrokh.alauncher.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.core.location.LocationManagerCompat
import com.gyanendrokh.alauncher.model.Weather
import com.gyanendrokh.alauncher.model.weatherCondition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume

/**
 * The current weather from [Open-Meteo](https://open-meteo.com). Null unless the user has [enabled]
 * it and granted the permission for the approximate location. Nothing is requested otherwise.
 */
class WeatherRepository(
    private val context: Context,
    scope: CoroutineScope,
    private val enabled: StateFlow<Boolean>
) {
    private val refreshRequests = Channel<Unit>(Channel.CONFLATED)

    private val _weather = MutableStateFlow<Weather?>(null)
    val weather: StateFlow<Weather?> = _weather.asStateFlow()

    /** Since the device was started, as the user can change the time. */
    private var updatedAt = 0L

    /** When no location was found, or null if there is no reason to wait before trying again. */
    @Volatile
    private var notLocatedAt: Long? = null

    init {
        scope.launch {
            enabled.collect { isEnabled ->
                // Doesn't wait for an update that may be running.
                if (!isEnabled) _weather.value = null
                notLocatedAt = null
                refresh()
            }
        }
        scope.launch(Dispatchers.IO) {
            for (request in refreshRequests) {
                try {
                    update()
                } catch (e: IOException) {
                    Log.w(TAG, "Unable to load the weather", e)
                } catch (e: JSONException) {
                    Log.w(TAG, "Unable to read the weather", e)
                } catch (e: SecurityException) {
                    Log.w(TAG, "The permission was just revoked", e)
                }
            }
        }
    }

    /** Only loads the weather again when it is not recent anymore. */
    fun refresh() {
        refreshRequests.trySend(Unit)
    }

    private suspend fun update() {
        if (!isAllowed()) {
            _weather.value = null
            return
        }

        val age = SystemClock.elapsedRealtime() - updatedAt
        if (_weather.value != null && age < RECENT_MILLIS) return
        // No weather is better than a wrong one, in case that it can't be loaded.
        if (age > OUTDATED_MILLIS) _weather.value = null

        val location = locate() ?: return
        val weather = load(location)

        // The user may have turned it off in the meantime.
        if (isAllowed()) {
            _weather.value = weather
            updatedAt = SystemClock.elapsedRealtime()
        }
    }

    private fun isAllowed() = enabled.value && ContextCompat.checkSelfPermission(
        context, Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    /** Uses a location that is already known if possible, which doesn't need any power. */
    @SuppressLint("MissingPermission")
    private suspend fun locate(): Location? {
        val manager = context.getSystemService<LocationManager>() ?: return null
        // Only has those that are turned on, and that work with the approximate location.
        val providers = manager.getProviders(true)

        val last = providers.mapNotNull(manager::getLastKnownLocation)
            .maxByOrNull { it.elapsedRealtimeNanos }
        if (last != null) {
            val age = SystemClock.elapsedRealtimeNanos() - last.elapsedRealtimeNanos
            if (age / 1_000_000 < OUTDATED_MILLIS) return last
        }

        // Otherwise it would try, and maybe use GPS, every time that the launcher is shown.
        val isWaiting = notLocatedAt?.let {
            SystemClock.elapsedRealtime() - it < LOCATION_RETRY_MILLIS
        } == true
        if (isWaiting) return last

        // Being turned on doesn't mean that a provider finds anything. The fused one may depend on
        // the network one, which the user can turn off.
        for (provider in PROVIDERS) {
            if (provider in providers) manager.locate(provider)?.let { return it }
        }

        notLocatedAt = SystemClock.elapsedRealtime()
        return last
    }

    @SuppressLint("MissingPermission")
    private suspend fun LocationManager.locate(provider: String): Location? =
        suspendCancellableCoroutine { continuation ->
            val cancellation = CancellationSignal()
            continuation.invokeOnCancellation { cancellation.cancel() }

            // Gives up after a while, with null.
            LocationManagerCompat.getCurrentLocation(
                this, provider, cancellation, ContextCompat.getMainExecutor(context)
            ) { continuation.resume(it) }
        }

    private fun load(location: Location): Weather? {
        // About 10 km, which is enough for the weather. The service doesn't have to know more.
        val latitude = "%.1f".format(Locale.ROOT, location.latitude)
        val longitude = "%.1f".format(Locale.ROOT, location.longitude)

        val connection = URL(
            "https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude" +
                    "&current=temperature_2m,weather_code,is_day"
        ).openConnection() as HttpURLConnection

        try {
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            // The default one has the model of the device.
            connection.setRequestProperty("User-Agent", "ALauncher")

            val current = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                .getJSONObject("current")

            return Weather(
                condition = weatherCondition(current.getInt("weather_code")) ?: return null,
                celsius = current.getDouble("temperature_2m"),
                isDay = current.getInt("is_day") == 1,
                isSouthern = location.latitude < 0
            )
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val TAG = "WeatherRepository"

        const val RECENT_MILLIS = 30 * 60 * 1000L
        const val OUTDATED_MILLIS = 2 * 60 * 60 * 1000L
        const val LOCATION_RETRY_MILLIS = 5 * 60 * 1000L
        const val TIMEOUT_MILLIS = 15_000

        /** From the best to the worst one. GPS is slow, but some devices have nothing else. */
        val PROVIDERS = listOfNotNull(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) LocationManager.FUSED_PROVIDER else null,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER
        )
    }
}
