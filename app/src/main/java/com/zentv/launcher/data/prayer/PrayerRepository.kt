package com.zentv.launcher.data.prayer

import android.content.Context
import com.zentv.launcher.data.location.City
import com.zentv.launcher.net.getString
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class Prayer { FAJR, SUNRISE, DHUHR, ASR, MAGHRIB, ISHA }

@Serializable
data class PrayerDay(
    val date: String,
    val cityId: String,
    /** Nom de la prière (enum) -> "HH:mm" */
    val times: Map<String, String>,
    val source: String,
) {
    fun time(p: Prayer): LocalTime? = times[p.name]?.let { runCatching { LocalTime.parse(it) }.getOrNull() }

    /** Prochaine prière (le lever du soleil est exclu). Après Isha → Fajr (lendemain). */
    fun next(now: LocalTime): Pair<Prayer, LocalTime>? {
        val ordered = listOf(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA)
        ordered.forEach { p -> time(p)?.let { if (it.isAfter(now)) return p to it } }
        return time(Prayer.FAJR)?.let { Prayer.FAJR to it }
    }
}

/**
 * Horaires de prière calibrés Tunisie :
 *  1) API Aladhan, méthode 18 = « Tunisia » (Ministère des Affaires Religieuses) ;
 *  2) repli hors-ligne : calcul astronomique local (Fajr 18°, Isha 18°, Asr Shafi'i).
 * Résultat mis en cache par jour et par ville.
 */
class PrayerRepository(context: Context, private val http: OkHttpClient, private val json: Json) {

    private val prefs = context.getSharedPreferences("prayer_cache", Context.MODE_PRIVATE)
    private val tunis = ZoneId.of("Africa/Tunis")

    fun today(): LocalDate = LocalDate.now(tunis)

    fun cached(city: City, date: LocalDate): PrayerDay? = prefs.getString(key(city, date), null)
        ?.let { runCatching { json.decodeFromString(PrayerDay.serializer(), it) }.getOrNull() }

    suspend fun get(city: City, date: LocalDate = today()): PrayerDay {
        cached(city, date)?.takeIf { it.source == "aladhan" }?.let { return it }
        val online = runCatching { fetchAladhan(city, date) }.getOrNull()
        val day = online ?: cached(city, date) ?: compute(city, date)
        if (online != null) {
            prefs.edit().clear()
                .putString(key(city, date), json.encodeToString(PrayerDay.serializer(), online)).apply()
        }
        return day
    }

    private fun key(city: City, date: LocalDate) = "${city.id}_$date"

    private suspend fun fetchAladhan(city: City, date: LocalDate): PrayerDay {
        val d = date.format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))
        val url = "https://api.aladhan.com/v1/timings/$d?latitude=${city.lat}&longitude=${city.lon}" +
            "&method=18&school=0&timezonestring=Africa/Tunis"
        val timings = json.parseToJsonElement(http.getString(url))
            .jsonObject["data"]!!.jsonObject["timings"]!!.jsonObject
        val map = mapOf(
            Prayer.FAJR to "Fajr", Prayer.SUNRISE to "Sunrise", Prayer.DHUHR to "Dhuhr",
            Prayer.ASR to "Asr", Prayer.MAGHRIB to "Maghrib", Prayer.ISHA to "Isha",
        ).mapKeys { it.key.name }.mapValues { (_, apiName) ->
            timings[apiName]!!.jsonPrimitive.content.trim().take(5)
        }
        return PrayerDay(date.toString(), city.id, map, "aladhan")
    }

    private fun compute(city: City, date: LocalDate): PrayerDay {
        val offsetHours = tunis.rules.getOffset(date.atStartOfDay(tunis).toInstant()).totalSeconds / 3600.0
        val times = PrayerCalculator.compute(date, city.lat, city.lon, offsetHours)
        val fmt = DateTimeFormatter.ofPattern("HH:mm")
        return PrayerDay(date.toString(), city.id, times.mapKeys { it.key.name }.mapValues { it.value.format(fmt) }, "local")
    }
}
