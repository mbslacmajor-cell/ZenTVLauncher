package com.zentv.launcher.ui.apps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import com.zentv.launcher.R
import com.zentv.launcher.data.apps.AppInfo
import com.zentv.launcher.ui.LauncherViewModel
import com.zentv.launcher.ui.components.AppCard
import com.zentv.launcher.ui.components.AppOptionsDialog
import com.zentv.launcher.ui.components.ScreenTitle
import com.zentv.launcher.ui.home.handleAppAction
import com.zentv.launcher.ui.theme.ZenColors
import kotlinx.coroutines.delay

/** Grille de toutes les applications (ou uniquement IPTV si [iptvOnly]). */
@Composable
fun AllAppsScreen(vm: LauncherViewModel, iptvOnly: Boolean) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val apps = if (iptvOnly) state.iptv else state.allApps
    var menuApp by remember { mutableStateOf<AppInfo?>(null) }
    val first = remember { FocusRequester() }

    LaunchedEffect(apps.isNotEmpty()) {
        if (apps.isNotEmpty()) { delay(60); runCatching { first.requestFocus() } }
    }

    Column(Modifier.fillMaxSize().padding(start = 48.dp, end = 48.dp, top = 24.dp)) {
        ScreenTitle(
            text = stringResource(if (iptvOnly) R.string.iptv_section else R.string.all_apps),
            subtitle = stringResource(if (iptvOnly) R.string.iptv_subtitle else R.string.all_apps_subtitle, apps.size),
        )
        if (apps.isEmpty()) {
            Text(
                stringResource(if (iptvOnly) R.string.iptv_empty else R.string.loading),
                color = ZenColors.TextSecondary, fontSize = 18.sp,
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(136.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 40.dp),
        ) {
            itemsIndexed(apps, key = { _, a -> a.packageName }) { index, app ->
                AppCard(
                    app = app,
                    iconCache = vm.iconCache,
                    width = 136.dp,
                    alwaysShowLabel = true,
                    onClick = { vm.launch(app) },
                    onLongClick = { menuApp = app },
                    focusModifier = Modifier
                        .then(if (index == 0) Modifier.focusRequester(first) else Modifier)
                        .onPreviewKeyEvent {
                            if (it.key == Key.Menu && it.type == KeyEventType.KeyUp) { menuApp = app; true } else false
                        },
                )
            }
        }
    }

    menuApp?.let { app ->
        AppOptionsDialog(
            app = app,
            isFavorite = vm.isFavorite(app.packageName),
            isIptv = vm.isIptv(app),
            canMove = false,
            onAction = { handleAppAction(context, vm, app, it) },
            onDismiss = { menuApp = null },
        )
    }
}
