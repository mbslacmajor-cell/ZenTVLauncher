package com.zentv.launcher.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.zentv.launcher.data.apps.AppIconCache
import com.zentv.launcher.data.apps.AppInfo
import com.zentv.launcher.data.apps.AppVisual
import com.zentv.launcher.ui.theme.ZenColors

private val CardShape = RoundedCornerShape(14.dp)

/**
 * Carte d'application façon Apple TV : bannière 16:9, agrandissement + halo au focus,
 * nom affiché uniquement sous la carte focalisée.
 */
@Composable
fun AppCard(
    app: AppInfo,
    iconCache: AppIconCache,
    width: Dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusModifier: Modifier = Modifier,
    moving: Boolean = false,
    alwaysShowLabel: Boolean = false,
) {
    val visual by produceState<AppVisual?>(iconCache.peek(app.packageName), app.packageName) {
        if (value == null) value = iconCache.load(app)
    }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val labelAlpha by animateFloatAsState(if (focused || alwaysShowLabel || moving) 1f else 0f, label = "label")

    Column(modifier.width(width), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            onLongClick = onLongClick,
            interactionSource = interaction,
            modifier = focusModifier.fillMaxWidth().aspectRatio(16f / 9f),
            shape = ClickableSurfaceDefaults.shape(CardShape),
            scale = ClickableSurfaceDefaults.scale(focusedScale = if (moving) 1.14f else 1.1f),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = Color(0x40FFFFFF),
                focusedContainerColor = Color(0x66FFFFFF),
            ),
            border = ClickableSurfaceDefaults.border(
                border = if (moving) Border(BorderStroke(3.dp, ZenColors.Accent), shape = CardShape) else Border.None,
                focusedBorder = Border(
                    BorderStroke(if (moving) 3.dp else 2.dp, if (moving) ZenColors.Accent else Color.White.copy(alpha = 0.9f)),
                    shape = CardShape,
                ),
            ),
            glow = ClickableSurfaceDefaults.glow(focusedGlow = Glow(Color.White.copy(alpha = 0.3f), 14.dp)),
        ) {
            val v = visual
            when {
                v == null -> Box(
                    Modifier.fillMaxSize().background(
                        Brush.linearGradient(listOf(Color(0xFF3A3A3C), Color(0xFF1C1C1E)))
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(app.label.take(1).uppercase(), fontSize = 34.sp, color = Color.White, fontWeight = FontWeight.Bold)
                }
                v.isBanner -> Image(v.bitmap, app.label, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else -> Box(
                    Modifier.fillMaxSize().background(
                        Brush.linearGradient(listOf(Color(0xFF2C2C2E), Color(0xFF121214)))
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(v.bitmap, app.label, Modifier.fillMaxHeight(0.62f).aspectRatio(1f))
                }
            }
            if (moving) {
                Box(
                    Modifier.fillMaxSize().background(Color(0x66000000)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("◀   ▶", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Text(
            text = app.label,
            modifier = Modifier.padding(top = 10.dp).alpha(labelAlpha),
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
