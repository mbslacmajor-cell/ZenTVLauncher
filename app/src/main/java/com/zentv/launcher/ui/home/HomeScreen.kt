package com.zentv.launcher.ui.home

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import com.zentv.launcher.R
import com.zentv.launcher.data.apps.AppInfo
import com.zentv.launcher.system.SystemActions
import com.zentv.launcher.ui.LauncherViewModel
import com.zentv.launcher.ui.Screen
import com.zentv.launcher.ui.components.AppAction
import com.zentv.launcher.ui.components.AppCard
import com.zentv.launcher.ui.components.AppOptionsDialog
import com.zentv.launcher.ui.components.DefaultLauncherDialog
import com.zentv.launcher.ui.components.GlassButton
import com.zentv.launcher.ui.components.PrayerDialog
import com.zentv.launcher.ui.components.SectionTitle
import com.zentv.launcher.ui.components.TopBar
import com.zentv.launcher.ui.components.WeatherDialog
import com.zentv.launcher.ui.components.NewsTicker
import com.zentv.launcher.ui.components.NewsDialog
import com.zentv.launcher.ui.components.PosterRow
import com.zentv.launcher.ui.components.MediaDialog
import com.zentv.launcher.data.media.MediaItem
import com.zentv.launcher.ui.components.rememberNow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Actions du menu contextuel, partagées entre l'accueil et la grille d'applications. */
fun handleAppAction(
    context: Context,
    vm: LauncherViewModel,
    app: AppInfo,
    action: AppAction,
    onMove: () -> Unit = {},
) {
    when (action) {
        AppAction.OPEN -> vm.launch(app)
        AppAction.MOVE -> onMove()
        AppAction.TOGGLE_FAVORITE -> vm.toggleFavorite(app.packageName)
        AppAction.INFO -> SystemActions.openAppDetails(context, app.packageName)
        AppAction.UNINSTALL -> SystemActions.uninstall(context, app.packageName)
    }
}

@Composable
fun HomeScreen(vm: LauncherViewModel, onNavigate: (Screen) -> Unit) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val weather by vm.weather.collectAsStateWithLifecycle()
    val prayers by vm.prayers.collectAsStateWithLifecycle()
    val city by vm.city.collectAsStateWithLifecycle()
    val news by vm.news.collectAsStateWithLifecycle()
    val arabic by vm.arabic.collectAsStateWithLifecycle()
    val newReleases by vm.newReleases.collectAsStateWithLifecycle()
    var showNews by remember { mutableStateOf(false) }
    var mediaItem by remember { mutableStateOf<MediaItem?>(null) }
    val now = rememberNow()

    var movingPkg by remember { mutableStateOf<String?>(null) }
    var menuApp by remember { mutableStateOf<AppInfo?>(null) }
    var showWeather by remember { mutableStateOf(false) }
    var showPrayers by remember { mutableStateOf(false) }
    var showHomeFix by remember { mutableStateOf(false) }
    var resumeTick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumeTick++ }
    val homeOk = remember(resumeTick) { SystemActions.homeButtonOk(context) }

    val firstFocus = remember { FocusRequester() }
    var initialFocusDone by remember { mutableStateOf(false) }
    LaunchedEffect(state.loaded) {
        if (state.loaded && !initialFocusDone) {
            delay(60)
            runCatching { firstFocus.requestFocus() }
            initialFocusDone = true
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(start = 48.dp, end = 48.dp, top = 24.dp) // zone de sécurité overscan TV
    ) {
        TopBar(
            now = now,
            use24h = settings.use24h,
            city = city,
            weather = weather,
            prayers = prayers,
            onWeatherClick = { showWeather = true },
            onPrayerClick = { showPrayers = true },
            onSettingsClick = { onNavigate(Screen.SETTINGS) },
        )
        NewsTicker(news = news, onClick = { showNews = true }, modifier = Modifier.padding(top = 6.dp))

        // Rangées défilables : collées en bas quand tout tient à l'écran,
        // sinon défilement automatique quand le focus descend (D-Pad ▼).
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Bottom),
            contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
        ) {
            // ---------------- Favoris (réorganisables) ----------------
            // Bouton HOME encore capté par le launcher Google => bandeau de correction
            if (!homeOk) {
                item(key = "home_fix") {
                    GlassButton(
                        onClick = { showHomeFix = true },
                        modifier = Modifier.padding(bottom = 6.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text("⚠️", fontSize = 14.sp)
                        Text(stringResource(R.string.home_fix_banner), fontSize = 13.sp)
                    }
                }
            }
            item(key = "fav_title") { SectionTitle(stringResource(R.string.favorites)) }
            item(key = "fav_row") {
                if (state.favorites.isEmpty()) {
                    GlassButton(
                        onClick = { onNavigate(Screen.ALL_APPS) },
                        modifier = Modifier.padding(vertical = 12.dp).focusRequester(firstFocus),
                    ) { Text(stringResource(R.string.add_favorites_hint), fontSize = 16.sp) }
                } else {
                    FavoritesRow(
                        vm = vm,
                        favorites = state.favorites,
                        movingPkg = movingPkg,
                        firstFocus = firstFocus,
                        onStopMoving = { movingPkg = null },
                        onLongClick = { menuApp = it },
                    )
                }
            }

            // ---------------- Nouveautés recommandées en Tunisie ----------------
            if (newReleases.isNotEmpty()) {
                item(key = "new_title") { SectionTitle("🎬 " + stringResource(R.string.media_new)) }
                item(key = "new_row") { PosterRow(newReleases) { mediaItem = it } }
            }

            // ---------------- Films & séries arabes ----------------
            if (arabic.isNotEmpty()) {
                item(key = "ar_title") { SectionTitle("🌙 " + stringResource(R.string.media_arabic)) }
                item(key = "ar_row") { PosterRow(arabic) { mediaItem = it } }
            }

            // Pas de clé TMDB : invitation discrète à l'ajouter
            if (newReleases.isEmpty() && arabic.isEmpty() && !vm.hasTmdbKey()) {
                item(key = "tmdb_hint") {
                    GlassButton(
                        onClick = { onNavigate(Screen.SETTINGS) },
                        modifier = Modifier.padding(start = 8.dp, top = 6.dp, bottom = 4.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                    ) { Text("🎬  " + stringResource(R.string.media_key_hint), fontSize = 13.sp) }
                }
            }

            // ---------------- Raccourcis ----------------
            item(key = "quick") { QuickActions(onNavigate = onNavigate, context = context) }
        }
    }

    menuApp?.let { app ->
        AppOptionsDialog(
            app = app,
            isFavorite = vm.isFavorite(app.packageName),
            canMove = vm.isFavorite(app.packageName),
            onAction = { action -> handleAppAction(context, vm, app, action) { movingPkg = app.packageName } },
            onDismiss = { menuApp = null },
        )
    }
    if (showWeather) WeatherDialog(weather, city, onChangeCity = { onNavigate(Screen.SETTINGS) }) { showWeather = false }
    if (showHomeFix) DefaultLauncherDialog { showHomeFix = false }
    if (showPrayers) PrayerDialog(prayers, city, settings.use24h) { showPrayers = false }
    if (showNews) NewsDialog(news) { showNews = false }
    mediaItem?.let { MediaDialog(it) { mediaItem = null } }
}

@Composable
private fun FavoritesRow(
    vm: LauncherViewModel,
    favorites: List<AppInfo>,
    movingPkg: String?,
    firstFocus: FocusRequester,
    onStopMoving: () -> Unit,
    onLongClick: (AppInfo) -> Unit,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var exitOnKeyUp by remember { mutableStateOf(false) }

    LazyRow(
        state = listState,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        itemsIndexed(favorites, key = { _, a -> a.packageName }) { index, app ->
            val moving = movingPkg == app.packageName
            AppCard(
                app = app,
                iconCache = vm.iconCache,
                width = 120.dp,
                moving = moving,
                onClick = { if (!moving) vm.launch(app) },
                onLongClick = { if (!moving) onLongClick(app) },
                focusModifier = Modifier
                    .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier)
                    .onPreviewKeyEvent { ev ->
                        if (!moving) {
                            // Touche Menu de la télécommande => menu contextuel
                            if (ev.key == Key.Menu && ev.type == KeyEventType.KeyUp) { onLongClick(app); return@onPreviewKeyEvent true }
                            return@onPreviewKeyEvent false
                        }
                        val down = ev.type == KeyEventType.KeyDown
                        when (ev.key) {
                            Key.DirectionLeft, Key.DirectionRight -> {
                                if (down) {
                                    var delta = if (ev.key == Key.DirectionRight) 1 else -1
                                    if (rtl) delta = -delta
                                    vm.moveFavorite(app.packageName, delta)
                                    val target = (index + delta).coerceIn(0, favorites.lastIndex)
                                    scope.launch { runCatching { listState.animateScrollToItem((target - 1).coerceAtLeast(0)) } }
                                }
                                true
                            }
                            // OK / Retour : valide la nouvelle position (au relâchement, pour ne pas déclencher de clic)
                            Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Back, Key.Escape -> {
                                if (down) exitOnKeyUp = true
                                else if (exitOnKeyUp) { exitOnKeyUp = false; onStopMoving() }
                                true
                            }
                            Key.DirectionUp, Key.DirectionDown -> true
                            else -> false
                        }
                    },
            )
        }
    }
    if (movingPkg != null) {
        Text(
            stringResource(R.string.move_hint),
            color = androidx.compose.ui.graphics.Color.White,
            fontSize = 14.sp,
            modifier = Modifier.padding(start = 12.dp, bottom = 4.dp),
        )
    } else {
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun QuickActions(onNavigate: (Screen) -> Unit, context: Context) {
    data class QA(val emoji: String, val label: Int, val action: () -> Unit)
    val actions = listOf(
        QA("▦", R.string.all_apps) { onNavigate(Screen.ALL_APPS) },
        QA("🛰️", R.string.dns_tester) { onNavigate(Screen.DNS) },
        QA("⚡", R.string.speed_test) { onNavigate(Screen.SPEED) },
        QA("🖥️", R.string.tv_settings) { SystemActions.openTvSettings(context) },
        QA("⚙️", R.string.launcher_settings) { onNavigate(Screen.SETTINGS) },
    )
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
    ) {
        items(actions) { qa ->
            GlassButton(onClick = qa.action, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp)) {
                Text(qa.emoji, fontSize = 15.sp)
                Text(stringResource(qa.label), fontSize = 14.sp)
            }
        }
    }
}
