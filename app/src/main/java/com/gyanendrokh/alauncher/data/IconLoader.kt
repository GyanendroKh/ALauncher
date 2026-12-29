package com.gyanendrokh.alauncher.data

import android.content.Context
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.model.AppEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Renders app icons at the size they are shown, off the main thread, and caches them. */
class IconLoader(private val context: Context, private val repository: AppRepository) {

    private val cache = LruCache<String, ImageBitmap>(MAX_ICONS)

    fun cached(app: AppEntity): ImageBitmap? = cache[app.cacheKey]

    suspend fun load(app: AppEntity): ImageBitmap = cached(app) ?: withContext(Dispatchers.IO) {
        val size = context.resources.getDimensionPixelSize(R.dimen.app_icon_size)
        val icon = repository.loadActivityInfo(app)?.getBadgedIcon(0)
            ?: context.packageManager.defaultActivityIcon

        icon.toBitmap(width = size, height = size).asImageBitmap()
            .also { cache.put(app.cacheKey, it) }
    }

    private val AppEntity.cacheKey get() = "$key@$iconVersion"

    private companion object {
        const val MAX_ICONS = 300
    }
}
