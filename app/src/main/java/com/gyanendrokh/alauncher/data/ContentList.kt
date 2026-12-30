package com.gyanendrokh.alauncher.data

import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Personal data of the user that is read from [uri], and read again whenever it changes. Empty
 * unless the user has [enabled] it and granted the [permission].
 */
class ContentList<T>(
    private val context: Context,
    scope: CoroutineScope,
    private val enabled: StateFlow<Boolean>,
    private val permission: String,
    private val uri: Uri,
    private val query: (ContentResolver) -> List<T>
) {
    private val refreshRequests = Channel<Unit>(Channel.CONFLATED)

    private val _items = MutableStateFlow<List<T>>(emptyList())
    val items: StateFlow<List<T>> = _items.asStateFlow()

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = refresh()
    }

    @Volatile
    private var isObserving = false

    init {
        scope.launch { enabled.collect { refresh() } }
        scope.launch(Dispatchers.IO) {
            for (request in refreshRequests) {
                try {
                    update()
                } catch (e: RuntimeException) {
                    // SecurityException, or whatever goes wrong in the other app.
                    Log.w(TAG, "Unable to read $uri", e)
                }
            }
        }
    }

    fun refresh() {
        refreshRequests.trySend(Unit)
    }

    /** Cheaper than [refresh]: only does something when the permission may have been granted. */
    fun refreshIfMissing() {
        if (enabled.value && !isObserving) refresh()
    }

    private fun update() {
        val isAllowed = enabled.value && ContextCompat.checkSelfPermission(context, permission) ==
                PackageManager.PERMISSION_GRANTED

        if (isAllowed && !isObserving) {
            context.contentResolver.registerContentObserver(uri, true, observer)
        } else if (!isAllowed && isObserving) {
            context.contentResolver.unregisterContentObserver(observer)
        }
        isObserving = isAllowed

        _items.value = if (isAllowed) query(context.contentResolver) else emptyList()
    }

    private companion object {
        const val TAG = "ContentList"
    }
}
