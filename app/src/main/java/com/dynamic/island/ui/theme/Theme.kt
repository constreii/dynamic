package com.dynamic.island.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Scheme = darkColorScheme(
    primary = TextPrimary,
    onPrimary = Color(0xFF0A0A0A),
    secondary = AccentBlue,
    onSecondary = Color(0xFF0A0A0A),
    background = PureBlack,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF1C1C1E),
    onSurfaceVariant = TextSecondary,
    outline = Color.White.copy(alpha = 0.08f)
)

@Composable
fun DynamicIslandTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Scheme,
        typography = Typography,
        content = content
    )
}
