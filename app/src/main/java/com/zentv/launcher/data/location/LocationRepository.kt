package com.zentv.launcher.data.location

import com.zentv.launcher.net.getString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient

/**
 * Géolocalisation par adresse IP (les box TV n'ont pas de GPS).
 * Renvoie la ville tunisienne la plus proche, ou null si l'IP n'est pas en Tunisie.
 */
class LocationRepository(private val http: OkHttpClient, private val json: Json) {

    suspend fun detectCity(): City? = runCatching {
        val root = json.parseToJsonElement(http.getString("https://ipwho.is/")).jsonObject
        if (root["success"]?.jsonPrimitive?.booleanOrNull == false) return@runCatching null
        val country = root["country_code"]?.jsonPrimitive?.content
        val lat = root["latitude"]?.jsonPrimitive?.doubleOrNull
        val lon = root["longitude"]?.jsonPrimitive?.doubleOrNull
        if (country != "TN" || lat == null || lon == null) null else TunisianCities.nearest(lat, lon)
    }.getOrNull()
}
