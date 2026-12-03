package com.zentv.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zentv.launcher.ui.apps.AllAppsScreen
import com.zentv.launcher.ui.components.WallpaperBackground
import com.zentv.launcher.ui.home.HomeScreen
import com.zentv.launcher.ui.settings.SettingsScreen
import com.zentv.launcher.ui.tools.DnsTestScreen
import com.zentv.launcher.ui.tools.SpeedTestScreen
import kotlinx.coroutines.flow.Flow

enum class Screen { HOME, ALL_APPS, IPTV, DNS, SPEED, SETTINGS }

/**
 * Navigation minimaliste (sans bibliothèque) : un seul état, retour = accueil.
 * Le fond d'écran reste partagé entre les écrans pour une transition fluide.
 */
@Composable
fun LauncherRoot(vm: LauncherViewModel, homeEvents: Flow<Unit>) {
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    val wallpaper by vm.wallpaper.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    // Bouton HOME de la télécommande => retour immédiat à l'accueil
    LaunchedEffect(Unit) { homeEvents.collect { screen = Screen.HOME } }
    // Sur l'accueil, RETOUR ne quitte jamais le launcher
    BackHandler(enabled = true) { if (screen != Screen.HOME) screen = Screen.HOME }

    Box(Modifier.fillMaxSize()) {
        WallpaperBackground(
            wallpaper = wallpaper,
            kenBurns = settings.kenBurns && screen == Screen.HOME,
            dim = if (screen == Screen.HOME) 0f else 0.55f,
        )
        AnimatedContent(
            targetState = screen,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
            label = "screen",
        ) { target ->
            when (target) {
                Screen.HOME -> HomeScreen(vm) { screen = it }
                Screen.ALL_APPS -> AllAppsScreen(vm, iptvOnly = false)
                Screen.IPTV -> AllAppsScreen(vm, iptvOnly = true)
                Screen.DNS -> DnsTestScreen(viewModel<ToolsViewModel>())
                Screen.SPEED -> SpeedTestScreen(viewModel<ToolsViewModel>())
                Screen.SETTINGS -> SettingsScreen(vm)
            }
        }
    }
}
