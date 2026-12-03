package com.zentv.launcher.data.wallpaper

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import coil.ImageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.zentv.launcher.BuildConfig
import com.zentv.launcher.data.prefs.WallpaperCategory
import com.zentv.launcher.net.getString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import kotlin.random.Random

@Serializable
private data class PexelsResponse(val photos: List<PexelsPhoto> = emptyList())

@Serializable
private data class PexelsPhoto(val id: Long = 0, val src: PexelsSrc? = null)

@Serializable
private data class PexelsSrc(val original: String = "")

/**
 * Fonds d'écran 4K dynamiques :
 *  - Pexels (gratuit, clé API gratuite) : vraies catégories nature / villes ;
 *  - repli sans clé : Picsum (photos libres aléatoires).
 * Images téléchargées en 3840 px puis décodées à la taille de l'écran (mémoire maîtrisée).
 * Historique conservé : rotation hors-ligne depuis le cache disque.
 */
class WallpaperRepository(
    private val context: Context,
    private val http: OkHttpClient,
    private val json: Json,
    private val imageLoader: ImageLoader,
) {
    private val prefs = context.getSharedPreferences("wallpapers", Context.MODE_PRIVATE)
    private val queue = ArrayDeque<String>()
    private var queueCategory: WallpaperCategory? = null

    private val natureQueries = listOf(
        "nature landscape", "mountains", "forest aerial", "ocean coast", "waterfall",
        "sahara desert", "lake reflection", "mediterranean sea", "aurora", "valley",
    )
    private val cityQueries = listOf(
        "city skyline night", "city aerial", "cityscape", "architecture city",
        "skyscrapers", "old town street", "bridge city night",
    )

    fun lastShown(): String? = prefs.getString("last", null)

    private fun history(): List<String> =
        prefs.getString("history", null)?.split('\n')?.filter { it.isNotBlank() } ?: emptyList()

    fun markShown(url: String) {
        val h = (listOf(url) + history().filter { it != url }).take(30)
        prefs.edit().putString("last", url).putString("history", h.joinToString("\n")).apply()
    }

    /** Une URL hors-ligne (déjà en cache disque) autre que l'actuelle. */
    fun randomFromHistory(exclude: String?): String? = history().filter { it != exclude }.randomOrNull()

    suspend fun nextUrl(category: WallpaperCategory, userKey: String): String {
        if (queueCategory != category) { queue.clear(); queueCategory = category }
        if (queue.isEmpty()) refill(category, userKey)
        return queue.removeFirstOrNull() ?: picsumUrl()
    }

    private suspend fun refill(category: WallpaperCategory, userKey: String) {
        val key = userKey.ifBlank { BuildConfig.PEXELS_API_KEY }
        if (key.isNotBlank()) {
            val query = when (category) {
                WallpaperCategory.NATURE -> natureQueries.random()
                WallpaperCategory.CITY -> cityQueries.random()
                WallpaperCategory.MIXED -> (natureQueries + cityQueries).random()
            }
            runCatching {
                val url = "https://api.pexels.com/v1/search?query=${query.replace(" ", "%20")}" +
                    "&orientation=landscape&size=large&per_page=30&page=${Random.nextInt(1, 6)}"
                val body = http.getString(url, mapOf("Authorization" to key))
                json.decodeFromString(PexelsResponse.serializer(), body).photos
                    .mapNotNull { it.src?.original?.takeIf { o -> o.isNotBlank() } }
                    .map { "$it?auto=compress&cs=tinysrgb&w=3840&h=2160&fit=crop" }
                    .shuffled()
            }.onSuccess { queue.addAll(it) }
        }
        if (queue.isEmpty()) repeat(8) { queue.add(picsumUrl()) }
    }

    private fun picsumUrl() = "https://picsum.photos/seed/zentv${Random.nextInt(1, 1_000_000)}/3840/2160"

    /** Télécharge (ou lit le cache disque) et décode à la taille de l'écran. */
    suspend fun load(url: String): ImageBitmap? = withContext(Dispatchers.IO) {
        val dm = context.resources.displayMetrics
        val request = ImageRequest.Builder(context)
            .data(url)
            .size(dm.widthPixels.coerceAtLeast(1280), dm.heightPixels.coerceAtLeast(720))
            .diskCachePolicy(CachePolicy.ENABLED)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .allowHardware(false)
            .build()
        val result = imageLoader.execute(request)
        ((result as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap?.asImageBitmap()
    }
}
