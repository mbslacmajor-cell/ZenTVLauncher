package com.zentv.launcher.data.prayer

import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/**
 * Calcul astronomique des horaires (algorithme PrayTimes), paramètres Tunisie :
 * Fajr 18°, Isha 18°, Asr facteur 1 (Shafi'i/Maliki). Sert de repli hors-ligne.
 */
object PrayerCalculator {

    fun compute(
        date: LocalDate,
        lat: Double,
        lon: Double,
        tzHours: Double,
        fajrAngle: Double = 18.0,
        ishaAngle: Double = 18.0,
    ): Map<Prayer, LocalTime> {
        val jDate = julian(date.year, date.monthValue, date.dayOfMonth) - lon / (15.0 * 24.0)

        fun sunPosition(jd: Double): Pair<Double, Double> {
            val d = jd - 2451545.0
            val g = fixAngle(357.529 + 0.98560028 * d)
            val q = fixAngle(280.459 + 0.98564736 * d)
            val l = fixAngle(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g))
            val e = 23.439 - 0.00000036 * d
            val ra = fixHour(darctan2(dcos(e) * dsin(l), dcos(l)) / 15.0)
            val eqt = q / 15.0 - ra
            val decl = darcsin(dsin(e) * dsin(l))
            return decl to eqt
        }

        fun midDay(t: Double): Double = fixHour(12.0 - sunPosition(jDate + t).second)

        fun sunAngleTime(angle: Double, t: Double, ccw: Boolean): Double {
            val decl = sunPosition(jDate + t).first
            val noon = midDay(t)
            val x = (-dsin(angle) - dsin(decl) * dsin(lat)) / (dcos(decl) * dcos(lat))
            val tt = darccos(x.coerceIn(-1.0, 1.0)) / 15.0
            return noon + if (ccw) -tt else tt
        }

        fun asrTime(factor: Double, t: Double): Double {
            val decl = sunPosition(jDate + t).first
            val angle = -darccot(factor + dtan(abs(lat - decl)))
            return sunAngleTime(angle, t, false)
        }

        var times = doubleArrayOf(5.0, 6.0, 12.0, 13.0, 18.0, 18.0)
        repeat(2) {
            val p = times.map { it / 24.0 }
            times = doubleArrayOf(
                sunAngleTime(fajrAngle, p[0], true),
                sunAngleTime(0.833, p[1], true),
                midDay(p[2]),
                asrTime(1.0, p[3]),
                sunAngleTime(0.833, p[4], false),
                sunAngleTime(ishaAngle, p[5], false),
            )
        }
        val adjust = tzHours - lon / 15.0
        return Prayer.entries.zip(times.toList()).associate { (prayer, h) -> prayer to toLocalTime(h + adjust) }
    }

    private fun toLocalTime(hours: Double): LocalTime {
        val h = fixHour(hours + 0.5 / 60.0) // arrondi à la minute
        val hh = floor(h).toInt() % 24
        val mm = floor((h - floor(h)) * 60.0).toInt().coerceIn(0, 59)
        return LocalTime.of(hh, mm)
    }

    private fun julian(year0: Int, month0: Int, day: Int): Double {
        var year = year0
        var month = month0
        if (month <= 2) { year -= 1; month += 12 }
        val a = floor(year / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (year + 4716)) + floor(30.6001 * (month + 1)) + day + b - 1524.5
    }

    private fun dsin(d: Double) = sin(Math.toRadians(d))
    private fun dcos(d: Double) = cos(Math.toRadians(d))
    private fun dtan(d: Double) = tan(Math.toRadians(d))
    private fun darcsin(x: Double) = Math.toDegrees(asin(x))
    private fun darccos(x: Double) = Math.toDegrees(acos(x))
    private fun darctan2(y: Double, x: Double) = Math.toDegrees(atan2(y, x))
    private fun darccot(x: Double) = Math.toDegrees(atan(1.0 / x))
    private fun fixAngle(a: Double) = fix(a, 360.0)
    private fun fixHour(a: Double) = fix(a, 24.0)
    private fun fix(a: Double, b: Double): Double {
        val r = a - b * floor(a / b)
        return if (r < 0) r + b else r
    }
}
