package com.zentv.launcher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.zentv.launcher.R
import com.zentv.launcher.system.SystemActions
import com.zentv.launcher.ui.theme.ZenColors

/** Explique comment faire ouvrir Larine TV par le bouton HOME (Google TV compris). */
@Composable
fun DefaultLauncherDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    ZenDialog(title = stringResource(R.string.home_fix_title), onDismiss = onDismiss) { first ->
        LazyColumn(Modifier.heightIn(max = 300.dp)) {
            item { Text(stringResource(R.string.home_fix_steps), color = Color.White, fontSize = 15.sp) }
            item {
                Text(stringResource(R.string.home_fix_adb), color = ZenColors.TextSecondary, fontSize = 14.sp)
            }
            item {
                Text(
                    SystemActions.adbAllowRestricted(context) + "\n" + SystemActions.adbEnableService(context) +
                        "\n\n" + stringResource(R.string.home_fix_adb_disable) + "\n" + SystemActions.ADB_DISABLE_STOCK,
                    color = ZenColors.TextSecondary, fontSize = 12.sp, fontFamily = FontFamily.Monospace,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassButton(
                onClick = { SystemActions.openAccessibilitySettings(context); onDismiss() },
                modifier = Modifier.focusRequester(first),
            ) { Text(stringResource(R.string.open_accessibility)) }
            GlassButton(onClick = { SystemActions.openAppDetails(context, context.packageName); onDismiss() }) {
                Text(stringResource(R.string.action_app_info))
            }
            GlassButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        }
    }
}
