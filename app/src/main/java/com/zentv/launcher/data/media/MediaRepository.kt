package com.zentv.launcher.data.media

import android.content.Context
import com.zentv.launcher.BuildConfig
import com.zentv.launcher.net.getString
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.time.LocalDate

@Serializable
data class MediaItem(
    val id: Long,
    val title: String,
    val year: String = "",
    val rating: Double = 0.0,
    val overview: String = "",
    val posterUrl: String? = null,
    val isSeries: Boolean = false,
)

@Serializable
private data class TmdbPage(val results: List<TmdbResult> = emptyList())

@Serializable
private data class TmdbResult(
    val id: Long = 0,
    val title: String? = null,
    val name: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("vote_average") val vote: Double = 0.0,
    val overview: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("media_type") val mediaType: String? = null,
)

/**
 * Films & séries via TMDB (clé API gratuite) :
 *  - « Arabe » : films et séries en langue arabe récents les plus populaires ;
 *  - « Nouveautés en Tunisie » : sorties récentes disponibles en streaming en Tunisie (watch_region=TN),
 *    avec repli sur les tendances de la semaine.
 * Cache local de 6 h.
 */
class MediaRepository(context: Context, private val http: OkHttpClient, private val json: Json) {

    private val prefs = context.getSharedPreferences("media_cache", Context.MODE_PRIVATE)
    private val listSer = ListSerializer(MediaItem.serializer())
    private val base = "https://api.themoviedb.org/3"

    fun effectiveKey(userKey: String) = userKey.ifBlank { BuildConfig.TMDB_API_KEY }

    fun cached(kind: String, lang: String): List<MediaItem> = prefs.getString("${kind}_$lang", null)
        ?.let { runCatching { json.decodeFromString(listSer, it) }.getOrNull() } ?: emptyList()

    fun isFresh(kind: String, lang: String): Boolean =
        System.currentTimeMillis() - prefs.getLong("${kind}_${lang}_t", 0) < 6 * 3600_000L

    private fun save(kind: String, lang: String, items: List<MediaItem>) {
        prefs.edit().putString("${kind}_$lang", json.encodeToString(listSer, items))
            .putLong("${kind}_${lang}_t", System.currentTimeMillis()).apply()
    }

    private fun tmdbLang(lang: String) = when (lang) { "ar" -> "ar"; "en" -> "en-US"; else -> "fr-FR" }

    private suspend fun page(path: String, key: String, isSeries: Boolean?): List<MediaItem> {
        val sep = if (path.contains('?')) '&' else '?'
        val bearer = key.length > 60 // jeton v4 (lecture) ou clé v3
        val url = "$base$path" + if (bearer) "" else "${sep}api_key=$key"
        val headers = if (bearer) mapOf("Authorization" to "Bearer $key") else emptyMap()
        val page = json.decodeFromString(TmdbPage.serializer(), http.getString(url, headers))
        return page.results.filter { !it.posterPath.isNullOrBlank() }.map { r ->
            val series = isSeries ?: (r.mediaType == "tv")
            MediaItem(
                id = r.id,
                title = (r.title ?: r.name).orEmpty(),
                year = (r.releaseDate ?: r.firstAirDate).orEmpty().take(4),
                rating = r.vote,
                overview = r.overview.orEmpty(),
                posterUrl = "https://image.tmdb.org/t/p/w342${r.posterPath}",
                isSeries = series,
            )
        }
    }

    private fun interleave(a: List<MediaItem>, b: List<MediaItem>): List<MediaItem> {
        val out = mutableListOf<MediaItem>()
        for (i in 0 until maxOf(a.size, b.size)) {
            a.getOrNull(i)?.let(out::add); b.getOrNull(i)?.let(out::add)
        }
        return out.distinctBy { (if (it.isSeries) "tv" else "mv") + it.id }.take(20)
    }

    /** Derniers films / séries arabes recommandés. */
    suspend fun arabic(userKey: String, lang: String): List<MediaItem>? {
        val key = effectiveKey(userKey).ifBlank { return null }
        return runCatching {
            coroutineScope {
                val since = LocalDate.now().minusYears(2)
                val l = tmdbLang(lang)
                val movies = async {
                    page("/discover/movie?with_original_language=ar&sort_by=popularity.desc&vote_count.gte=5" +
                        "&primary_release_date.gte=$since&language=$l", key, false)
                }
                val series = async {
                    page("/discover/tv?with_original_language=ar&sort_by=popularity.desc" +
                        "&first_air_date.gte=$since&language=$l", key, true)
                }
                interleave(series.await(), movies.await())
            }
        }.getOrNull()?.also { if (it.isNotEmpty()) save("arabic", lang, it) }
    }

    /** Nouveautés recommandées en Tunisie (streaming disponible en TN). */
    suspend fun newInTunisia(userKey: String, lang: String): List<MediaItem>? {
        val key = effectiveKey(userKey).ifBlank { return null }
        return runCatching {
            coroutineScope {
                val since = LocalDate.now().minusMonths(6)
                val l = tmdbLang(lang)
                val movies = async {
                    page("/discover/movie?watch_region=TN&with_watch_monetization_types=flatrate%7Cfree%7Cads" +
                        "&sort_by=popularity.desc&primary_release_date.gte=$since&language=$l", key, false)
                }
                val series = async {
                    page("/discover/tv?watch_region=TN&with_watch_monetization_types=flatrate%7Cfree%7Cads" +
                        "&sort_by=popularity.desc&first_air_date.gte=$since&language=$l", key, true)
                }
                val merged = interleave(movies.await(), series.await())
                merged.ifEmpty { page("/trending/all/week?language=$l", key, null) }
            }
        }.getOrNull()?.also { if (it.isNotEmpty()) save("new", lang, it) }
    }
}
