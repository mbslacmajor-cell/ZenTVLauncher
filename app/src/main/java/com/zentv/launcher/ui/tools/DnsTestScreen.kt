package com.zentv.launcher.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import com.zentv.launcher.R
import com.zentv.launcher.net.DnsResult
import com.zentv.launcher.net.PrivateDnsManager
import com.zentv.launcher.system.SystemActions
import com.zentv.launcher.ui.ToolsViewModel
import com.zentv.launcher.ui.components.GlassButton
import com.zentv.launcher.ui.components.ScreenTitle
import com.zentv.launcher.ui.components.ZenDialog
import com.zentv.launcher.ui.theme.ZenColors
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun DnsTestScreen(vm: ToolsViewModel) {
    val context = LocalContext.current
    val state by vm.dns.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<DnsResult?>(null) }
    val startFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(60); runCatching { startFocus.requestFocus() } }

    Column(Modifier.fillMaxSize().padding(horizontal = 56.dp, vertical = 32.dp)) {
        ScreenTitle(stringResource(R.string.dns_tester), stringResource(R.string.dns_subtitle))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            GlassButton(onClick = { vm.runDnsTest() }, modifier = Modifier.focusRequester(startFocus)) {
                Text(if (state.running) "⏳" else "▶", fontSize = 18.sp)
                Text(stringResource(if (state.running) R.string.testing else R.string.start_test), fontSize = 18.sp)
            }
            Text(
                stringResource(R.string.dns_current_private, state.currentPrivateDns ?: stringResource(R.string.automatic)),
                color = ZenColors.TextSecondary, fontSize = 15.sp,
            )
        }
        state.fastest?.let { best ->
            Text(
                stringResource(R.string.dns_fastest, best.server.provider, best.server.ip, best.medianMs!!.roundToInt()),
                color = ZenColors.Good, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 14.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        val maxMs = (state.results.mapNotNull { it.medianMs }.maxOrNull() ?: 100.0).coerceAtLeast(20.0)
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 4.dp),
        ) {
            items(state.results, key = { it.server.ip }) { r ->
                DnsRow(r, isBest = r == state.fastest, maxMs = maxMs) { selected = r }
            }
            items(state.pending, key = { "p" + it.ip }) { s ->
                Text("…  ${s.provider}  ${s.ip}", color = ZenColors.TextSecondary, fontSize = 16.sp,
                    modifier = Modifier.padding(start = 20.dp, top = 6.dp))
            }
        }
    }

    selected?.let { r ->
        val canApply = PrivateDnsManager.canApply(context)
        val host = r.server.dotHost
        ZenDialog(
            title = "${r.server.provider} — ${r.server.ip}",
            onDismiss = { selected = null },
            message = when {
                host == null -> stringResource(R.string.dns_no_dot, r.server.ip)
                canApply -> stringResource(R.string.dns_apply_ready, host)
                !PrivateDnsManager.isSupported() -> stringResource(R.string.dns_manual_old, r.server.ip)
                else -> stringResource(R.string.dns_manual, host, r.server.ip, PrivateDnsManager.adbCommand(context))
            },
        ) { first ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (host != null && canApply) {
                    GlassButton(onClick = { vm.applyPrivateDns(host); selected = null }, modifier = Modifier.focusRequester(first)) {
                        Text(stringResource(R.string.dns_apply))
                    }
                    GlassButton(onClick = { vm.applyPrivateDns(null); selected = null }) {
                        Text(stringResource(R.string.dns_reset_auto))
                    }
                } else {
                    GlassButton(onClick = { SystemActions.openNetworkSettings(context); selected = null }, modifier = Modifier.focusRequester(first)) {
                        Text(stringResource(R.string.open_network_settings))
                    }
                }
                GlassButton(onClick = { selected = null }) { Text(stringResource(R.string.close)) }
            }
        }
    }
}

@Composable
private fun DnsRow(r: DnsResult, isBest: Boolean, maxMs: Double, onClick: () -> Unit) {
    val ms = r.medianMs
    val color = when {
        ms == null -> ZenColors.Bad
        ms < 30 -> ZenColors.Good
        ms < 80 -> ZenColors.Warn
        else -> ZenColors.Bad
    }
    GlassButton(onClick = onClick, modifier = Modifier.fillMaxWidth(), focusedScale = 1.02f, selected = isBest) {
        Text(if (isBest) "🏆" else "•", fontSize = 18.sp, modifier = Modifier.width(30.dp))
        Column(Modifier.width(260.dp)) {
            Text(r.server.provider, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(r.server.ip, fontSize = 14.sp, fontFamily = FontFamily.Monospace)
        }
        Box(
            Modifier
                .weight(1f)
                .height(10.dp)
                .background(Color(0x22FFFFFF), RoundedCornerShape(5.dp))
        ) {
            if (ms != null) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth((ms / maxMs).toFloat().coerceIn(0.03f, 1f))
                        .background(color, RoundedCornerShape(5.dp))
                )
            }
        }
        Text(
            if (ms != null) "${ms.roundToInt()} ms" else stringResource(R.string.timeout),
            fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(110.dp),
        )
        Text(stringResource(R.string.loss_pct, r.lossPct), fontSize = 14.sp, modifier = Modifier.width(110.dp))
    }
}
