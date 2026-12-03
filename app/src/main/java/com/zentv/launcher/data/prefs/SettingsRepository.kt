package com.zentv.launcher.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore("launcher_settings")

enum class WallpaperCategory { MIXED, NATURE, CITY }

data class LauncherSettings(
    val cityId: String = "tunis",
    val autoLocate: Boolean = true,
    val wallpaperCategory: WallpaperCategory = WallpaperCategory.MIXED,
    val wallpaperIntervalMin: Int = 15,
    val kenBurns: Boolean = false, // désactivé par défaut : économise le GPU des box d'entrée de gamme
    val pexelsKey: String = "",
    val tmdbKey: String = "",
    val favorites: List<String> = emptyList(),
    val favoritesInitialized: Boolean = false,
    val showIptvRow: Boolean = true,
    val use24h: Boolean = true,
    val iptvAdded: Set<String> = emptySet(),
    val iptvRemoved: Set<String> = emptySet(),
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val CITY = stringPreferencesKey("city")
        val AUTO_LOCATE = booleanPreferencesKey("auto_locate")
        val WP_CATEGORY = stringPreferencesKey("wp_category")
        val WP_INTERVAL = intPreferencesKey("wp_interval")
        val KEN_BURNS = booleanPreferencesKey("ken_burns")
        val PEXELS_KEY = stringPreferencesKey("pexels_key")
        val TMDB_KEY = stringPreferencesKey("tmdb_key")
        val FAVORITES = stringPreferencesKey("favorites")
        val FAVORITES_INIT = booleanPreferencesKey("favorites_init")
        val IPTV_ROW = booleanPreferencesKey("iptv_row")
        val USE_24H = booleanPreferencesKey("use_24h")
        val IPTV_ADDED = stringSetPreferencesKey("iptv_added")
        val IPTV_REMOVED = stringSetPreferencesKey("iptv_removed")
    }

    val settings: Flow<LauncherSettings> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { p ->
            val defaults = LauncherSettings()
            LauncherSettings(
                cityId = p[Keys.CITY] ?: defaults.cityId,
                autoLocate = p[Keys.AUTO_LOCATE] ?: defaults.autoLocate,
                wallpaperCategory = p[Keys.WP_CATEGORY]
                    ?.let { runCatching { WallpaperCategory.valueOf(it) }.getOrNull() }
                    ?: defaults.wallpaperCategory,
                wallpaperIntervalMin = p[Keys.WP_INTERVAL] ?: defaults.wallpaperIntervalMin,
                kenBurns = p[Keys.KEN_BURNS] ?: defaults.kenBurns,
                pexelsKey = p[Keys.PEXELS_KEY] ?: "",
                tmdbKey = p[Keys.TMDB_KEY] ?: "",
                favorites = p[Keys.FAVORITES]?.split('|')?.filter { it.isNotBlank() } ?: emptyList(),
                favoritesInitialized = p[Keys.FAVORITES_INIT] ?: false,
                showIptvRow = p[Keys.IPTV_ROW] ?: defaults.showIptvRow,
                use24h = p[Keys.USE_24H] ?: defaults.use24h,
                iptvAdded = p[Keys.IPTV_ADDED] ?: emptySet(),
                iptvRemoved = p[Keys.IPTV_REMOVED] ?: emptySet(),
            )
        }

    suspend fun current(): LauncherSettings = settings.first()

    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        context.dataStore.edit { block(it) }
    }

    suspend fun setCity(id: String) = edit { it[Keys.CITY] = id }
    suspend fun setAutoLocate(v: Boolean) = edit { it[Keys.AUTO_LOCATE] = v }
    suspend fun setWallpaperCategory(c: WallpaperCategory) = edit { it[Keys.WP_CATEGORY] = c.name }
    suspend fun setWallpaperInterval(min: Int) = edit { it[Keys.WP_INTERVAL] = min }
    suspend fun setKenBurns(v: Boolean) = edit { it[Keys.KEN_BURNS] = v }
    suspend fun setPexelsKey(key: String) = edit { it[Keys.PEXELS_KEY] = key.trim() }
    suspend fun setTmdbKey(key: String) = edit { it[Keys.TMDB_KEY] = key.trim() }
    suspend fun setShowIptvRow(v: Boolean) = edit { it[Keys.IPTV_ROW] = v }
    suspend fun setUse24h(v: Boolean) = edit { it[Keys.USE_24H] = v }

    suspend fun setFavorites(list: List<String>) = edit {
        it[Keys.FAVORITES] = list.distinct().joinToString("|")
        it[Keys.FAVORITES_INIT] = true
    }

    /** Marque / démarque manuellement une application comme IPTV (prioritaire sur la détection auto). */
    suspend fun setIptvOverride(pkg: String, isIptv: Boolean) = edit {
        val added = (it[Keys.IPTV_ADDED] ?: emptySet()).toMutableSet()
        val removed = (it[Keys.IPTV_REMOVED] ?: emptySet()).toMutableSet()
        if (isIptv) { added += pkg; removed -= pkg } else { removed += pkg; added -= pkg }
        it[Keys.IPTV_ADDED] = added
        it[Keys.IPTV_REMOVED] = removed
    }
}
