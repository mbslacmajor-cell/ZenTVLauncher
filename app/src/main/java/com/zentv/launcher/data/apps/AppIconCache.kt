package com.zentv.launcher.data.apps

import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppVisual(val bitmap: ImageBitmap, val isBanner: Boolean)

/**
 * Cache mémoire (LRU, ~32 Mo) des bannières TV / icônes, chargées hors du thread UI.
 * Les bannières 16:9 (style Apple TV) sont privilégiées, l'icône sert de repli.
 */
class AppIconCache(private val context: Context) {

    private val cache = object : LruCache<String, AppVisual>(32 * 1024 * 1024) {
        override fun sizeOf(key: String, value: AppVisual): Int =
            value.bitmap.width * value.bitmap.height * 4
    }

    fun peek(pkg: String): AppVisual? = cache.get(pkg)

    suspend fun load(app: AppInfo): AppVisual? = cache.get(app.packageName) ?: withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val component = ComponentName(app.packageName, app.activityName)
        val banner: Drawable? = runCatching { pm.getActivityBanner(component) }.getOrNull()
            ?: runCatching { pm.getApplicationBanner(app.packageName) }.getOrNull()
        val visual = runCatching {
            if (banner != null) {
                AppVisual(banner.toBitmap(400, 225).asImageBitmap(), isBanner = true)
            } else {
                val icon = runCatching { pm.getActivityIcon(component) }.getOrNull()
                    ?: pm.getApplicationIcon(app.packageName)
                AppVisual(icon.toBitmap(192, 192).asImageBitmap(), isBanner = false)
            }
        }.getOrNull()
        visual?.also { cache.put(app.packageName, it) }
    }
}
