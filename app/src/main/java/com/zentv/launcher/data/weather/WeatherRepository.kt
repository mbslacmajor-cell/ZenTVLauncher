package com.zentv.launcher.data.weather

import android.content.Context
import com.zentv.launcher.data.location.City
import com.zentv.launcher.net.getString
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

@Serializable
data class WeatherData(
    val cityId: String,
    val temperature: Double,
    val feelsLike: Double? = null,
    val humidity: Int? = null,
    val code: Int = 0,
    val windKmh: Double? = null,
    val isDay: Boolean = true,
    val max: Double? = null,
    val min: Double? = null,
    val fetchedAt: Long = 0,
)

@Serializable
private data class OmResponse(val current: OmCurrent? = null, val daily: OmDaily? = null)

@Serializable
private data class OmCurrent(
    @SerialName("temperature_2m") val temperature: Double = 0.0,
    @SerialName("apparent_temperature") val feelsLike: Double? = null,
    @SerialName("relative_humidity_2m") val humidity: Double? = null,
    @SerialName("weather_code") val code: Int = 0,
    @SerialName("wind_speed_10m") val wind: Double? = null,
    @SerialName("is_day") val isDay: Int = 1,
)

@Serializable
private data class OmDaily(
    @SerialName("temperature_2m_max") val max: List<Double?> = emptyList(),
    @SerialName("temperature_2m_min") val min: List<Double?> = emptyList(),
)

/** Météo via Open-Meteo (gratuit, sans clé, modèles haute résolution). Cache local pour affichage instantané. */
class WeatherRepository(context: Context, private val http: OkHttpClient, private val json: Json) {

    private val prefs = context.getSharedPreferences("weather_cache", Context.MODE_PRIVATE)

    fun cached(cityId: String): WeatherData? = prefs.getString("last", null)
        ?.let { runCatching { json.decodeFromString(WeatherData.serializer(), it) }.getOrNull() }
        ?.takeIf { it.cityId == cityId }

    suspend fun fetch(city: City): WeatherData? = runCatching {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}" +
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,is_day" +
            "&daily=temperature_2m_max,temperature_2m_min&timezone=Africa%2FTunis&forecast_days=1"
        val r = json.decodeFromString(OmResponse.serializer(), http.getString(url))
        val c = r.current ?: return@runCatching null
        WeatherData(
            cityId = city.id,
            temperature = c.temperature,
            feelsLike = c.feelsLike,
            humidity = c.humidity?.toInt(),
            code = c.code,
            windKmh = c.wind,
            isDay = c.isDay == 1,
            max = r.daily?.max?.firstOrNull(),
            min = r.daily?.min?.firstOrNull(),
            fetchedAt = System.currentTimeMillis(),
        ).also { prefs.edit().putString("last", json.encodeToString(WeatherData.serializer(), it)).apply() }
    }.getOrNull()
}

/** Codes météo WMO → emoji + clé de description. */
object WeatherCodes {
    fun emoji(code: Int, isDay: Boolean): String = when (code) {
        0 -> if (isDay) "☀️" else "🌙"
        1, 2 -> if (isDay) "⛅" else "☁️"
        3 -> "☁️"
        45, 48 -> "🌫️"
        in 51..57 -> "🌦️"
        in 61..67 -> "🌧️"
        in 71..77 -> "❄️"
        in 80..82 -> "🌦️"
        85, 86 -> "🌨️"
        in 95..99 -> "⛈️"
        else -> "🌡️"
    }

    enum class Kind { CLEAR, PARTLY, CLOUDY, FOG, DRIZZLE, RAIN, SNOW, SHOWERS, STORM, UNKNOWN }

    fun kind(code: Int): Kind = when (code) {
        0 -> Kind.CLEAR
        1, 2 -> Kind.PARTLY
        3 -> Kind.CLOUDY
        45, 48 -> Kind.FOG
        in 51..57 -> Kind.DRIZZLE
        in 61..67 -> Kind.RAIN
        in 71..77, 85, 86 -> Kind.SNOW
        in 80..82 -> Kind.SHOWERS
        in 95..99 -> Kind.STORM
        else -> Kind.UNKNOWN
    }
}
