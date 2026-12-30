package com.gyanendrokh.alauncher.data

import android.content.Context
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.gyanendrokh.alauncher.model.AppEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Renders app icons at the size (in pixels) they are shown, off the main thread, and caches them. */
class IconLoader(private val context: Context, private val repository: AppRepository) {

    private val cache = LruCache<String, ImageBitmap>(MAX_ICONS)

    fun cached(app: AppEntity, size: Int): ImageBitmap? = cache[app.cacheKey(size)]

    suspend fun load(app: AppEntity, size: Int): ImageBitmap =
        cached(app, size) ?: withContext(Dispatchers.IO) {
            val icon = repository.loadActivityInfo(app)?.getBadgedIcon(0)
                ?: context.packageManager.defaultActivityIcon

            icon.toBitmap(width = size, height = size).asImageBitmap()
                .also { cache.put(app.cacheKey(size), it) }
        }

    private fun AppEntity.cacheKey(size: Int) = "$key@$iconVersion@$size"

    private companion object {
        const val MAX_ICONS = 300
    }
}
