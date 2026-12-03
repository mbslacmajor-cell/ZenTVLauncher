package com.zentv.launcher.data.location

import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class City(
    val id: String,
    val nameFr: String,
    val nameAr: String,
    val nameEn: String,
    val lat: Double,
    val lon: Double,
) {
    fun displayName(locale: Locale): String = when (locale.language) {
        "ar" -> nameAr
        "en" -> nameEn
        else -> nameFr
    }
}

/** Chefs-lieux des 24 gouvernorats + villes touristiques majeures. */
object TunisianCities {
    val all: List<City> = listOf(
        City("tunis", "Tunis", "تونس", "Tunis", 36.8065, 10.1815),
        City("ariana", "Ariana", "أريانة", "Ariana", 36.8625, 10.1956),
        City("ben_arous", "Ben Arous", "بن عروس", "Ben Arous", 36.7531, 10.2189),
        City("manouba", "La Manouba", "منوبة", "Manouba", 36.8101, 10.0956),
        City("nabeul", "Nabeul", "نابل", "Nabeul", 36.4561, 10.7376),
        City("hammamet", "Hammamet", "الحمامات", "Hammamet", 36.4000, 10.6167),
        City("zaghouan", "Zaghouan", "زغوان", "Zaghouan", 36.4029, 10.1429),
        City("bizerte", "Bizerte", "بنزرت", "Bizerte", 37.2744, 9.8739),
        City("beja", "Béja", "باجة", "Beja", 36.7256, 9.1817),
        City("jendouba", "Jendouba", "جندوبة", "Jendouba", 36.5011, 8.7802),
        City("kef", "Le Kef", "الكاف", "El Kef", 36.1826, 8.7149),
        City("siliana", "Siliana", "سليانة", "Siliana", 36.0849, 9.3708),
        City("sousse", "Sousse", "سوسة", "Sousse", 35.8256, 10.6084),
        City("monastir", "Monastir", "المنستير", "Monastir", 35.7643, 10.8113),
        City("mahdia", "Mahdia", "المهدية", "Mahdia", 35.5047, 11.0622),
        City("sfax", "Sfax", "صفاقس", "Sfax", 34.7406, 10.7603),
        City("kairouan", "Kairouan", "القيروان", "Kairouan", 35.6781, 10.0963),
        City("kasserine", "Kasserine", "القصرين", "Kasserine", 35.1676, 8.8365),
        City("sidi_bouzid", "Sidi Bouzid", "سيدي بوزيد", "Sidi Bouzid", 35.0382, 9.4849),
        City("gabes", "Gabès", "قابس", "Gabes", 33.8815, 10.0982),
        City("medenine", "Médenine", "مدنين", "Medenine", 33.3549, 10.5055),
        City("djerba", "Djerba", "جربة", "Djerba", 33.8752, 10.8575),
        City("tataouine", "Tataouine", "تطاوين", "Tataouine", 32.9297, 10.4518),
        City("gafsa", "Gafsa", "قفصة", "Gafsa", 34.4250, 8.7842),
        City("tozeur", "Tozeur", "توزر", "Tozeur", 33.9197, 8.1335),
        City("kebili", "Kébili", "قبلي", "Kebili", 33.7044, 8.9690),
    )

    fun byId(id: String): City = all.firstOrNull { it.id == id } ?: all.first()

    fun nearest(lat: Double, lon: Double): City = all.minBy { distanceKm(lat, lon, it.lat, it.lon) }

    private fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }
}
