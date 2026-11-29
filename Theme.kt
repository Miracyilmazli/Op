package com.deviceoptimizer.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BackgroundDeep = Color(0xFF0B0F14)
val SurfaceDark = Color(0xFF141A21)
val AccentCyan = Color(0xFF00E5C7)
val AccentRed = Color(0xFFFF5252)
val AccentAmber = Color(0xFFFFC107)
val TextPrimary = Color(0xFFF2F5F7)
val TextSecondary = Color(0xFF8A96A3)

private val DarkOptimizerColorScheme = darkColorScheme(
    background = BackgroundDeep,
    surface = SurfaceDark,
    primary = AccentCyan,
    error = AccentRed,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onPrimary = BackgroundDeep
)

@Composable
fun DeviceOptimizerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkOptimizerColorScheme,
        content = content
    )
}

/** Tehdit/performans seviyesine göre tutarlı renk döndürür. */
fun colorForScore(score: Int): Color = when {
    score >= 70 -> AccentCyan
    score >= 40 -> AccentAmber
    else -> AccentRed
}
