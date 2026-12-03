package com.zentv.launcher

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.zentv.launcher.data.apps.AppIconCache
import com.zentv.launcher.data.apps.AppRepository
import com.zentv.launcher.data.location.LocationRepository
import com.zentv.launcher.data.media.MediaRepository
import com.zentv.launcher.data.news.NewsRepository
import com.zentv.launcher.data.prayer.PrayerRepository
import com.zentv.launcher.data.prefs.SettingsRepository
import com.zentv.launcher.data.wallpaper.WallpaperRepository
import com.zentv.launcher.data.weather.WeatherRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

class LauncherApp : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(): ImageLoader = container.imageLoader
}

/** Injection de dépendances manuelle : zéro framework, démarrage instantané. */
class AppContainer(app: Application) {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    /** Client HTTP partagé (API météo / prières / Pexels) avec petit cache disque. */
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .cache(Cache(File(app.cacheDir, "http"), 8L * 1024 * 1024))
        .build()

    /** Chargeur d'images : cache disque dédié aux fonds d'écran 4K (fonctionne hors-ligne). */
    val imageLoader: ImageLoader = ImageLoader.Builder(app)
        .okHttpClient(http.newBuilder().cache(null).readTimeout(40, TimeUnit.SECONDS).build())
        .memoryCache { MemoryCache.Builder(app).maxSizePercent(0.15).build() }
        .diskCache {
            DiskCache.Builder()
                .directory(app.cacheDir.resolve("wallpapers"))
                .maxSizeBytes(300L * 1024 * 1024)
                .build()
        }
        .respectCacheHeaders(false)
        .crossfade(false)
        .build()

    val settings = SettingsRepository(app)
    val apps = AppRepository(app, appScope)
    val iconCache = AppIconCache(app)
    val location = LocationRepository(http, json)
    val weather = WeatherRepository(app, http, json)
    val prayer = PrayerRepository(app, http, json)
    val wallpapers = WallpaperRepository(app, http, json, imageLoader)
    val news = NewsRepository(app, http, json)
    val media = MediaRepository(app, http, json)
}
