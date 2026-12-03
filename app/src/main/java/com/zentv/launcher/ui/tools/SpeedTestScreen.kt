package com.zentv.launcher.ui.tools

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import com.zentv.launcher.R
import com.zentv.launcher.net.SpeedPhase
import com.zentv.launcher.ui.ToolsViewModel
import com.zentv.launcher.ui.components.GlassButton
import com.zentv.launcher.ui.components.ScreenTitle
import com.zentv.launcher.ui.theme.ZenColors
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.log10

@Composable
fun SpeedTestScreen(vm: ToolsViewModel) {
    val s by vm.speed.collectAsStateWithLifecycle()
    val startFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(60); runCatching { startFocus.requestFocus() } }
    val running = s.phase in listOf(SpeedPhase.PING, SpeedPhase.DOWNLOAD, SpeedPhase.UPLOAD)

    Column(Modifier.fillMaxSize().padding(horizontal = 56.dp, vertical = 32.dp)) {
        ScreenTitle(stringResource(R.string.speed_test), stringResource(R.string.speed_subtitle))
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            // Jauge
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                val live = when (s.phase) {
                    SpeedPhase.DOWNLOAD, SpeedPhase.UPLOAD -> s.liveMbps
                    SpeedPhase.DONE -> s.downloadMbps ?: 0.0
                    else -> 0.0
                }
                Gauge(live, s.phase)
            }
            // Résultats
            Column(Modifier.width(420.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Metric("📶 " + stringResource(R.string.ping), s.pingMs?.let { "%.0f ms".format(Locale.US, it) })
                Metric("〰️ " + stringResource(R.string.jitter), s.jitterMs?.let { "%.1f ms".format(Locale.US, it) })
                Metric("⬇️ " + stringResource(R.string.download), s.downloadMbps?.let { fmtMbps(it) })
                Metric("⬆️ " + stringResource(R.string.upload), s.uploadMbps?.let { fmtMbps(it) })
                s.colo?.let {
                    Text(stringResource(R.string.speed_server, it), color = ZenColors.TextSecondary, fontSize = 14.sp)
                }
                if (s.phase == SpeedPhase.ERROR) {
                    Text(stringResource(R.string.speed_error), color = ZenColors.Bad, fontSize = 16.sp)
                }
                if (s.phase == SpeedPhase.DONE) {
                    Text(verdict(s.downloadMbps ?: 0.0), color = Color.White, fontSize = 16.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassButton(
                        onClick = { if (running) vm.cancelSpeedTest() else vm.runSpeedTest() },
                        modifier = Modifier.focusRequester(startFocus),
                    ) {
                        Text(if (running) "■" else "▶", fontSize = 18.sp)
                        Text(stringResource(if (running) R.string.stop else R.string.start_test), fontSize = 18.sp)
                    }
                }
            }
        }
    }
}

private fun fmtMbps(v: Double) = if (v >= 100) "%.0f Mbps".format(Locale.US, v) else "%.1f Mbps".format(Locale.US, v)

@Composable
private fun verdict(mbps: Double): String = stringResource(
    when {
        mbps >= 50 -> R.string.verdict_excellent
        mbps >= 20 -> R.string.verdict_4k
        mbps >= 8 -> R.string.verdict_hd
        mbps >= 3 -> R.string.verdict_sd
        else -> R.string.verdict_slow
    }
)

@Composable
private fun Metric(label: String, value: String?) {
    Row(
        Modifier
            .background(Color(0x33FFFFFF), RoundedCornerShape(14.dp))
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = ZenColors.TextSecondary, fontSize = 17.sp, modifier = Modifier.width(200.dp))
        Text(value ?: "—", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Jauge logarithmique 0 → 1000 Mbps (lisible de l'ADSL à la fibre). */
@Composable
private fun Gauge(mbps: Double, phase: SpeedPhase) {
    val fraction = (log10(1 + mbps) / log10(1001.0)).toFloat().coerceIn(0f, 1f)
    val animated by animateFloatAsState(fraction, tween(300), label = "gauge")
    Box(Modifier.size(340.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 26.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(Color(0x33FFFFFF), 135f, 270f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(
                Brush.sweepGradient(listOf(ZenColors.Accent, ZenColors.Good, ZenColors.Accent)),
                135f, 270f * animated, false, Offset(inset, inset), arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (mbps >= 100) "%.0f".format(Locale.US, mbps) else "%.1f".format(Locale.US, mbps),
                color = Color.White, fontSize = 60.sp, fontWeight = FontWeight.Light)
            Text("Mbps", color = ZenColors.TextSecondary, fontSize = 18.sp)
            Text(
                stringResource(
                    when (phase) {
                        SpeedPhase.PING -> R.string.phase_ping
                        SpeedPhase.DOWNLOAD -> R.string.download
                        SpeedPhase.UPLOAD -> R.string.upload
                        SpeedPhase.DONE -> R.string.phase_done
                        SpeedPhase.ERROR -> R.string.phase_error
                        SpeedPhase.IDLE -> R.string.phase_ready
                    }
                ),
                color = ZenColors.Accent, fontSize = 16.sp, modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}
