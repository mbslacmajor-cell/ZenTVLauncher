package com.zentv.launcher.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

object ZenColors {
    val Accent = Color(0xFF0A84FF)
    val Good = Color(0xFF30D158)
    val Warn = Color(0xFFFFD60A)
    val Bad = Color(0xFFFF453A)
    val Glass = Color(0x33FFFFFF)
    val GlassStrong = Color(0x55FFFFFF)
    val Panel = Color(0xCC1C1C1E)
    val TextSecondary = Color(0xB3FFFFFF)
}

@Composable
fun ZenTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color.White,
            onPrimary = Color.Black,
            secondary = ZenColors.Accent,
            onSecondary = Color.White,
            background = Color.Black,
            onBackground = Color.White,
            surface = Color(0xFF1C1C1E),
            onSurface = Color.White,
            surfaceVariant = Color(0xFF2C2C2E),
            onSurfaceVariant = Color(0xFFEBEBF5),
        ),
        content = content,
    )
}
