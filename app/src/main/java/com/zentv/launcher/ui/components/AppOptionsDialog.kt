package com.zentv.launcher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.zentv.launcher.R
import com.zentv.launcher.data.apps.AppInfo

enum class AppAction { OPEN, MOVE, TOGGLE_FAVORITE, TOGGLE_IPTV, INFO, UNINSTALL }

/** Menu contextuel (appui long OK ou touche Menu de la télécommande). */
@Composable
fun AppOptionsDialog(
    app: AppInfo,
    isFavorite: Boolean,
    isIptv: Boolean,
    canMove: Boolean,
    onAction: (AppAction) -> Unit,
    onDismiss: () -> Unit,
) {
    ZenDialog(title = app.label, onDismiss = onDismiss) { first ->
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val items = buildList {
                add(AppAction.OPEN to stringResource(R.string.action_open))
                if (canMove) add(AppAction.MOVE to stringResource(R.string.action_move))
                add(
                    AppAction.TOGGLE_FAVORITE to stringResource(
                        if (isFavorite) R.string.action_remove_favorite else R.string.action_add_favorite
                    )
                )
                add(
                    AppAction.TOGGLE_IPTV to stringResource(
                        if (isIptv) R.string.action_unmark_iptv else R.string.action_mark_iptv
                    )
                )
                add(AppAction.INFO to stringResource(R.string.action_app_info))
                add(AppAction.UNINSTALL to stringResource(R.string.action_uninstall))
            }
            items.forEachIndexed { index, (action, label) ->
                GlassButton(
                    onClick = { onDismiss(); onAction(action) },
                    modifier = Modifier.fillMaxWidth().then(if (index == 0) Modifier.focusRequester(first) else Modifier),
                    focusedScale = 1.03f,
                ) { Text(label, fontSize = 18.sp) }
            }
        }
    }
}
