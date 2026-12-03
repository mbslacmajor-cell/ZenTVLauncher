package com.zentv.launcher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.ConfigurationCompat
import androidx.tv.material3.Text
import com.zentv.launcher.R
import com.zentv.launcher.data.location.City
import com.zentv.launcher.data.prayer.Prayer
import com.zentv.launcher.data.prayer.PrayerDay
import com.zentv.launcher.data.weather.WeatherCodes
import com.zentv.launcher.data.weather.WeatherData
import com.zentv.launcher.ui.theme.ZenColors
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun currentLocale(): Locale =
    ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()

/** Horloge : se met à jour à chaque changement de minute (coût quasi nul). */
@Composable
fun rememberNow(): LocalDateTime {
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            val ms = System.currentTimeMillis()
            delay(minOf(15_000L, 60_000L - ms % 60_000L + 50))
        }
    }
    return now
}

@Composable
fun prayerName(p: Prayer): String = stringResource(
    when (p) {
        Prayer.FAJR -> R.string.prayer_fajr
        Prayer.SUNRISE -> R.string.prayer_sunrise
        Prayer.DHUHR -> R.string.prayer_dhuhr
        Prayer.ASR -> R.string.prayer_asr
        Prayer.MAGHRIB -> R.string.prayer_maghrib
        Prayer.ISHA -> R.string.prayer_isha
    }
)

@Composable
fun weatherLabel(code: Int): String = stringResource(
    when (WeatherCodes.kind(code)) {
        WeatherCodes.Kind.CLEAR -> R.string.weather_clear
        WeatherCodes.Kind.PARTLY -> R.string.weather_partly
        WeatherCodes.Kind.CLOUDY -> R.string.weather_cloudy
        WeatherCodes.Kind.FOG -> R.string.weather_fog
        WeatherCodes.Kind.DRIZZLE -> R.string.weather_drizzle
        WeatherCodes.Kind.RAIN -> R.string.weather_rain
        WeatherCodes.Kind.SNOW -> R.string.weather_snow
        WeatherCodes.Kind.SHOWERS -> R.string.weather_showers
        WeatherCodes.Kind.STORM -> R.string.weather_storm
        WeatherCodes.Kind.UNKNOWN -> R.string.weather_unknown
    }
)

fun formatTime(t: LocalTime, use24h: Boolean, locale: Locale): String =
    t.format(DateTimeFormatter.ofPattern(if (use24h) "HH:mm" else "h:mm a", locale))

@Composable
fun TopBar(
    now: LocalDateTime,
    use24h: Boolean,
    city: City,
    weather: WeatherData?,
    prayers: PrayerDay?,
    onWeatherClick: () -> Unit,
    onPrayerClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = currentLocale()
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column {
            Text(
                formatTime(now.toLocalTime(), use24h, locale),
                color = Color.White, fontSize = 56.sp, fontWeight = FontWeight.Light,
            )
            Text(
                now.format(DateTimeFormatter.ofPattern("EEEE d MMMM", locale)).replaceFirstChar { it.titlecase(locale) },
                color = ZenColors.TextSecondary, fontSize = 18.sp,
            )
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassButton(onClick = onWeatherClick, shape = RoundedCornerShape(50), focusedScale = 1.08f) {
                if (weather != null) {
                    Text(WeatherCodes.emoji(weather.code, weather.isDay), fontSize = 20.sp)
                    Text("${weather.temperature.roundToInt()}°", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                } else {
                    Text("🌡️", fontSize = 20.sp)
                }
                Text(city.displayName(locale), fontSize = 16.sp)
            }
            val next = prayers?.next(now.toLocalTime())
            GlassButton(onClick = onPrayerClick, shape = RoundedCornerShape(50), focusedScale = 1.08f) {
                Text("🕌", fontSize = 20.sp)
                if (next != null) {
                    Text(prayerName(next.first), fontSize = 16.sp)
                    Text(formatTime(next.second, use24h, locale), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                } else {
                    Text("--:--", fontSize = 18.sp)
                }
            }
            GlassButton(onClick = onSettingsClick, shape = RoundedCornerShape(50), focusedScale = 1.08f,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
                Text("⚙️", fontSize = 20.sp)
            }
        }
    }
}

@Composable
fun WeatherDialog(weather: WeatherData?, city: City, onChangeCity: () -> Unit, onDismiss: () -> Unit) {
    val locale = currentLocale()
    ZenDialog(title = stringResource(R.string.weather_in, city.displayName(locale)), onDismiss = onDismiss) { first ->
        if (weather == null) {
            Text(stringResource(R.string.weather_unavailable), color = ZenColors.TextSecondary, fontSize = 18.sp)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(WeatherCodes.emoji(weather.code, weather.isDay), fontSize = 64.sp)
                Column {
                    Text("${weather.temperature.roundToInt()}°C", color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Light)
                    Text(weatherLabel(weather.code), color = ZenColors.TextSecondary, fontSize = 18.sp)
                }
            }
            val lines = buildList {
                weather.feelsLike?.let { add(stringResource(R.string.weather_feels_like, it.roundToInt())) }
                if (weather.min != null && weather.max != null)
                    add(stringResource(R.string.weather_min_max, weather.min.roundToInt(), weather.max.roundToInt()))
                weather.humidity?.let { add(stringResource(R.string.weather_humidity, it)) }
                weather.windKmh?.let { add(stringResource(R.string.weather_wind, it.roundToInt())) }
            }
            lines.forEach { Text(it, color = Color.White, fontSize = 17.sp) }
            Text(stringResource(R.string.weather_source), color = ZenColors.TextSecondary, fontSize = 13.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 8.dp)) {
            GlassButton(onClick = onDismiss, modifier = Modifier.focusRequester(first)) {
                Text(stringResource(R.string.close))
            }
            GlassButton(onClick = { onDismiss(); onChangeCity() }) { Text(stringResource(R.string.change_city)) }
        }
    }
}

@Composable
fun PrayerDialog(prayers: PrayerDay?, city: City, use24h: Boolean, onDismiss: () -> Unit) {
    val locale = currentLocale()
    val now = rememberNow().toLocalTime()
    ZenDialog(title = stringResource(R.string.prayer_times_in, city.displayName(locale)), onDismiss = onDismiss) { first ->
        if (prayers == null) {
            Text(stringResource(R.string.loading), color = ZenColors.TextSecondary)
        } else {
            val next = prayers.next(now)
            Prayer.entries.forEach { p ->
                val t = prayers.time(p) ?: return@forEach
                val isNext = next?.first == p
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        prayerName(p), color = if (isNext) ZenColors.Accent else Color.White,
                        fontSize = 20.sp, fontWeight = if (isNext) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.width(220.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        formatTime(t, use24h, locale), color = if (isNext) ZenColors.Accent else Color.White,
                        fontSize = 20.sp, fontWeight = if (isNext) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
            if (next != null) {
                var mins = Duration.between(now, next.second).toMinutes()
                if (mins < 0) mins += 24 * 60
                Text(
                    stringResource(R.string.prayer_in, prayerName(next.first), (mins / 60).toInt(), (mins % 60).toInt()),
                    color = ZenColors.TextSecondary, fontSize = 16.sp,
                )
            }
            Text(
                stringResource(if (prayers.source == "aladhan") R.string.prayer_source_online else R.string.prayer_source_offline),
                color = ZenColors.TextSecondary, fontSize = 13.sp,
            )
        }
        GlassButton(onClick = onDismiss, modifier = Modifier.focusRequester(first)) {
            Text(stringResource(R.string.close))
        }
    }
}
