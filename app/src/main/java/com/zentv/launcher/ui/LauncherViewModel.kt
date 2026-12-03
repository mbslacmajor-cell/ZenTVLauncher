package com.zentv.launcher.ui

import android.app.Application
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zentv.launcher.LauncherApp
import com.zentv.launcher.data.apps.AppInfo
import com.zentv.launcher.data.location.City
import com.zentv.launcher.data.location.TunisianCities
import com.zentv.launcher.data.media.MediaItem
import com.zentv.launcher.data.news.NewsItem
import com.zentv.launcher.util.LocaleHelper
import java.util.Locale
import com.zentv.launcher.data.prayer.PrayerDay
import com.zentv.launcher.data.prefs.LauncherSettings
import com.zentv.launcher.data.prefs.WallpaperCategory
import com.zentv.launcher.data.weather.WeatherData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate

data class HomeUiState(
    val loaded: Boolean = false,
    val allApps: List<AppInfo> = emptyList(),
    val favorites: List<AppInfo> = emptyList(),
    val iptv: List<AppInfo> = emptyList(),
)

data class Wallpaper(val url: String, val bitmap: ImageBitmap)

class LauncherViewModel(app: Application) : AndroidViewModel(app) {

    private val c = (app as LauncherApp).container
    val iconCache = c.iconCache

    val settings: StateFlow<LauncherSettings> =
        c.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, LauncherSettings())

    val uiState: StateFlow<HomeUiState> = combine(c.apps.apps, c.settings.settings) { apps, s ->
        val byPkg = apps.associateBy { it.packageName }
        HomeUiState(
            loaded = apps.isNotEmpty(),
            allApps = apps,
            favorites = s.favorites.mapNotNull { byPkg[it] },
            iptv = apps.filter { isIptv(it, s) },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, HomeUiState())

    private val _weather = MutableStateFlow<WeatherData?>(null)
    val weather: StateFlow<WeatherData?> = _weather.asStateFlow()

    private val _prayers = MutableStateFlow<PrayerDay?>(null)
    val prayers: StateFlow<PrayerDay?> = _prayers.asStateFlow()

    private val _wallpaper = MutableStateFlow<Wallpaper?>(null)
    val wallpaper: StateFlow<Wallpaper?> = _wallpaper.asStateFlow()

    private val _news = MutableStateFlow<List<NewsItem>>(emptyList())
    val news: StateFlow<List<NewsItem>> = _news.asStateFlow()

    private val _arabic = MutableStateFlow<List<MediaItem>>(emptyList())
    val arabic: StateFlow<List<MediaItem>> = _arabic.asStateFlow()

    private val _newReleases = MutableStateFlow<List<MediaItem>>(emptyList())
    val newReleases: StateFlow<List<MediaItem>> = _newReleases.asStateFlow()

    /** Langue de contenu (actualités / films) : celle de l'app, sinon celle du système. */
    private val contentLang: String = LocaleHelper.getLanguage(app).let { l ->
        if (l != "system") l else when (Locale.getDefault().language) { "ar" -> "ar"; "en" -> "en"; else -> "fr" }
    }

    fun hasTmdbKey(): Boolean = c.media.effectiveKey(settings.value.tmdbKey).isNotBlank()

    private val skipRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    val city: StateFlow<City> = settings.map { TunisianCities.byId(it.cityId) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, TunisianCities.byId("tunis"))

    init {
        viewModelScope.launch { initFavoritesIfNeeded() }
        viewModelScope.launch {
            val s = c.settings.current()
            if (s.autoLocate) c.location.detectCity()?.let { c.settings.setCity(it.id) }
        }
        // Affichage instantané depuis le cache (avant tout appel réseau)
        viewModelScope.launch {
            val s = c.settings.current()
            val city = TunisianCities.byId(s.cityId)
            _weather.value = c.weather.cached(city.id)
            _prayers.value = c.prayer.cached(city, c.prayer.today())
            _news.value = c.news.cached(contentLang)
            _arabic.value = c.media.cached("arabic", contentLang)
            _newReleases.value = c.media.cached("new", contentLang)
            c.wallpapers.lastShown()?.let { url -> c.wallpapers.load(url)?.let { _wallpaper.value = Wallpaper(url, it) } }
        }
    }

    fun isIptv(app: AppInfo, s: LauncherSettings = settings.value): Boolean =
        app.packageName !in s.iptvRemoved && (app.autoIptv || app.packageName in s.iptvAdded)

    /** Premier lancement : favoris pré-remplis avec les apps TV populaires puis IPTV. */
    private suspend fun initFavoritesIfNeeded() {
        if (c.settings.current().favoritesInitialized) return
        val apps = c.apps.apps.first { it.isNotEmpty() }
        val preferred = listOf(
            "com.google.android.youtube.tv", "com.netflix.ninja", "com.amazon.amazonvideo.livingroom",
            "com.disney.disneyplus", "com.google.android.youtube.tvmusic", "com.spotify.tv.android",
            "org.xbmc.kodi", "com.android.vending", "com.google.android.apps.tv.launcherx",
        )
        val byPkg = apps.associateBy { it.packageName }
        val initial = (preferred.mapNotNull { byPkg[it]?.packageName } +
            apps.filter { it.autoIptv }.map { it.packageName } +
            apps.filter { it.isTvApp }.map { it.packageName })
            .distinct().take(10)
        c.settings.setFavorites(initial)
    }

    // ------------------------------------------------------------------ Tâches au premier plan

    /** Lancées uniquement quand le launcher est visible (économie de bande passante / CPU). */
    suspend fun runForegroundJobs() = coroutineScope {
        c.apps.refresh()
        launchWeatherAndPrayers()
        launchWallpaperRotation()
        launchNewsAndMedia()
    }

    private fun CoroutineScope.launchNewsAndMedia() {
        launch {
            while (true) {
                c.news.fetch(contentLang)?.takeIf { it.isNotEmpty() }?.let { _news.value = it }
                delay(30 * 60_000L)
            }
        }
        launch {
            c.settings.settings.map { it.tmdbKey }.distinctUntilChanged().collectLatest { key ->
                var force = _arabic.value.isEmpty() || _newReleases.value.isEmpty()
                while (true) {
                    if (force || !c.media.isFresh("arabic", contentLang)) {
                        c.media.arabic(key, contentLang)?.takeIf { it.isNotEmpty() }?.let { _arabic.value = it }
                    }
                    if (force || !c.media.isFresh("new", contentLang)) {
                        c.media.newInTunisia(key, contentLang)?.takeIf { it.isNotEmpty() }?.let { _newReleases.value = it }
                    }
                    force = false
                    delay(60 * 60_000L)
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun CoroutineScope.launchWeatherAndPrayers() {
        launch {
            city.collectLatest { city ->
                c.weather.cached(city.id)?.let { _weather.value = it }
                while (true) {
                    c.weather.fetch(city)?.let { _weather.value = it }
                    delay(15 * 60_000L)
                }
            }
        }
        launch {
            city.collectLatest { city ->
                while (true) {
                    val today = c.prayer.today()
                    if (_prayers.value?.let { it.cityId != city.id || it.date != today.toString() || it.source != "aladhan" } != false) {
                        _prayers.value = c.prayer.get(city, today)
                    }
                    delay(30 * 60_000L) // vérifie le changement de jour / réessaie en ligne
                }
            }
        }
    }

    private fun CoroutineScope.launchWallpaperRotation() {
        launch {
            var firstConfig = true
            c.settings.settings.map { Triple(it.wallpaperCategory, it.wallpaperIntervalMin, it.pexelsKey) }
                .distinctUntilChanged()
                .collectLatest { (category, interval, key) ->
                    // Changement immédiat si aucun fond ou si l'utilisateur vient de changer la catégorie / la clé
                    if (_wallpaper.value == null || !firstConfig) showNextWallpaper(category, key)
                    firstConfig = false
                    while (true) {
                        withTimeoutOrNull(interval.coerceAtLeast(1) * 60_000L) { skipRequests.first() }
                        showNextWallpaper(category, key)
                    }
                }
        }
    }

    private suspend fun showNextWallpaper(category: WallpaperCategory, key: String) {
        repeat(3) {
            val url = c.wallpapers.nextUrl(category, key)
            val bmp = c.wallpapers.load(url)
            if (bmp != null) {
                _wallpaper.value = Wallpaper(url, bmp)
                c.wallpapers.markShown(url)
                return
            }
        }
        // Hors-ligne : rotation depuis l'historique en cache disque
        c.wallpapers.randomFromHistory(_wallpaper.value?.url)?.let { url ->
            c.wallpapers.load(url)?.let { _wallpaper.value = Wallpaper(url, it) }
        }
    }

    fun nextWallpaperNow() { skipRequests.tryEmit(Unit) }

    // ------------------------------------------------------------------ Actions applications

    fun launch(app: AppInfo) {
        val ctx = getApplication<Application>()
        c.apps.launchIntent(app.packageName)?.let { runCatching { ctx.startActivity(it) } }
    }

    fun isFavorite(pkg: String) = pkg in settings.value.favorites

    fun toggleFavorite(pkg: String) = viewModelScope.launch {
        val fav = c.settings.current().favorites
        c.settings.setFavorites(if (pkg in fav) fav - pkg else fav + pkg)
    }

    /** Déplace un favori de [delta] positions (réorganisation à la télécommande). */
    fun moveFavorite(pkg: String, delta: Int) = viewModelScope.launch {
        val visible = uiState.value.favorites.map { it.packageName }.toMutableList()
        val from = visible.indexOf(pkg)
        if (from < 0) return@launch
        val to = (from + delta).coerceIn(0, visible.lastIndex)
        if (to == from) return@launch
        visible.add(to, visible.removeAt(from))
        // conserve les favoris d'apps temporairement absentes (désinstallées/désactivées) en fin de liste
        val hidden = c.settings.current().favorites.filter { it !in visible }
        c.settings.setFavorites(visible + hidden)
    }

    fun setIptv(pkg: String, value: Boolean) = viewModelScope.launch { c.settings.setIptvOverride(pkg, value) }

    // ------------------------------------------------------------------ Réglages

    fun setCity(id: String) = viewModelScope.launch { c.settings.setAutoLocate(false); c.settings.setCity(id) }
    fun setAutoLocate(v: Boolean) = viewModelScope.launch {
        c.settings.setAutoLocate(v)
        if (v) c.location.detectCity()?.let { c.settings.setCity(it.id) }
    }
    fun setWallpaperCategory(cat: WallpaperCategory) = viewModelScope.launch { c.settings.setWallpaperCategory(cat) }
    fun setWallpaperInterval(min: Int) = viewModelScope.launch { c.settings.setWallpaperInterval(min) }
    fun setKenBurns(v: Boolean) = viewModelScope.launch { c.settings.setKenBurns(v) }
    fun setPexelsKey(k: String) = viewModelScope.launch { c.settings.setPexelsKey(k) }
    fun setTmdbKey(k: String) = viewModelScope.launch { c.settings.setTmdbKey(k) }
    fun setShowIptvRow(v: Boolean) = viewModelScope.launch { c.settings.setShowIptvRow(v) }
    fun setUse24h(v: Boolean) = viewModelScope.launch { c.settings.setUse24h(v) }

    fun today(): LocalDate = c.prayer.today()
}
