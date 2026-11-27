package com.musicplayer.phptv.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object TvColors {
    val Background = Color(0xFF060A13)
    val Surface = Color(0xFF0C1425)
    val SurfaceElevated = Color(0xFF131E36)
    val CardBorder = Color(0xFF1E2D4A)
    val Cyan = Color(0xFF38BDF8)
    val CyanDark = Color(0xFF0284C7)
    val Violet = Color(0xFF8B5CF6)
    val Emerald = Color(0xFF10B981)
    val Rose = Color(0xFFF43F5E)
    val Amber = Color(0xFFF59E0B)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
}

private val PhPlayerTvColorScheme = darkColorScheme(
    primary = TvColors.Cyan,
    secondary = TvColors.Violet,
    tertiary = TvColors.Emerald,
    background = TvColors.Background,
    surface = TvColors.Surface,
    surfaceVariant = TvColors.SurfaceElevated,
    onPrimary = Color(0xFF03111F),
    onSecondary = Color.White,
    onBackground = TvColors.TextPrimary,
    onSurface = TvColors.TextPrimary,
    onSurfaceVariant = TvColors.TextSecondary,
    error = TvColors.Rose
)

@Composable
fun PhPlayerTvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PhPlayerTvColorScheme,
        content = content
    )
}
