package com.zentv.launcher.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import com.zentv.launcher.ui.Wallpaper

/**
 * Fond plein écran : fondu enchaîné entre images (déjà décodées => aucun flash noir),
 * léger effet « Ken Burns » optionnel, et voile dégradé pour la lisibilité.
 */
@Composable
fun WallpaperBackground(wallpaper: Wallpaper?, kenBurns: Boolean, dim: Float) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        // L'état est lu uniquement dans graphicsLayer => aucune recomposition par image.
        val scaleState: State<Float>? = if (kenBurns) {
            rememberInfiniteTransition(label = "kenburns").animateFloat(
                initialValue = 1.0f,
                targetValue = 1.08f,
                animationSpec = infiniteRepeatable(tween(40_000, easing = LinearEasing), RepeatMode.Reverse),
                label = "scale",
            )
        } else null

        Crossfade(targetState = wallpaper, animationSpec = tween(1_400), label = "wallpaper") { wp ->
            if (wp != null) {
                Image(
                    bitmap = wp.bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        val sc = scaleState?.value ?: 1f
                        scaleX = sc; scaleY = sc
                    },
                )
            } else {
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.linearGradient(listOf(Color(0xFF0B1426), Color(0xFF000000), Color(0xFF12243F)))
                    )
                )
            }
        }
        // Voiles : haut (heure/météo) + bas (rangées d'apps)
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.55f),
                    0.25f to Color.Transparent,
                    0.55f to Color.Black.copy(alpha = 0.15f),
                    1f to Color.Black.copy(alpha = 0.85f),
                )
            )
        )
        if (dim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
    }
}
