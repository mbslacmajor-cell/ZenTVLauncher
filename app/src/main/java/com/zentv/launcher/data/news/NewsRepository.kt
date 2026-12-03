package com.zentv.launcher.data.news

import android.content.Context
import android.util.Xml
import com.zentv.launcher.net.getString
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader

@Serializable
data class NewsItem(val title: String, val source: String, val link: String)

/**
 * Actualités principales en Tunisie via le flux RSS de Mosaïque FM (FR / AR, gratuit, sans clé).
 * Cache local pour un affichage instantané.
 */
class NewsRepository(context: Context, private val http: OkHttpClient, private val json: Json) {

    private val prefs = context.getSharedPreferences("news_cache", Context.MODE_PRIVATE)
    private val serializer = ListSerializer(NewsItem.serializer())

    fun cached(lang: String): List<NewsItem> = prefs.getString("mfm_$lang", null)
        ?.let { runCatching { json.decodeFromString(serializer, it) }.getOrNull() } ?: emptyList()

    suspend fun fetch(lang: String): List<NewsItem>? = runCatching {
        // Mosaïque FM (1re radio de Tunisie) : flux RSS officiel FR / AR, vérifié et sans clé
        val url = if (lang == "ar") "https://www.mosaiquefm.net/ar/rss" else "https://www.mosaiquefm.net/fr/rss"
        val items = parse(http.getString(url)).take(15)
        if (items.isNotEmpty()) prefs.edit().putString("mfm_$lang", json.encodeToString(serializer, items)).apply()
        items
    }.getOrNull()

    private fun parse(xml: String): List<NewsItem> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))
        val out = mutableListOf<NewsItem>()
        var inItem = false
        var title = ""; var link = ""; var source = ""
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "item" -> { inItem = true; title = ""; link = ""; source = "" }
                    "title" -> if (inItem) title = parser.nextText().trim()
                    "link" -> if (inItem) link = parser.nextText().trim()
                    "source" -> if (inItem) source = parser.nextText().trim()
                }
                XmlPullParser.END_TAG -> if (parser.name == "item") {
                    inItem = false
                    // Google News ajoute « - Source » à la fin du titre
                    val clean = if (source.isNotEmpty() && title.endsWith(" - $source")) title.removeSuffix(" - $source") else title
                    if (clean.isNotBlank()) out += NewsItem(clean, source.ifBlank { "Mosaïque FM" }, link)
                }
            }
            event = parser.next()
        }
        return out
    }
}
