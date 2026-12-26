package com.qwen.dynamicisland.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object IslandColors {
    val Accent = Color(0xFF8B7CFF)
    val AccentDeep = Color(0xFF6C5CE7)
    val Accent2 = Color(0xFF37E6C3)
    val TextPrimary = Color(0xFFF2F2F7)
    val TextSecondary = Color(0xFF9CA3AF)
    val TextDim = Color(0xFF6B6B78)
    val Surface = Color(0xFF14141C)
    val SurfaceLight = Color(0xFF1C1C26)
    val Track = Color(0xFF2E2E3A)
    val Bg = Color(0xFF0A0A0F)
}

@Composable
fun IslandTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = IslandColors.Accent,
            secondary = IslandColors.Accent2,
            background = IslandColors.Bg,
            surface = IslandColors.Surface,
            onSurface = IslandColors.TextPrimary,
            onBackground = IslandColors.TextPrimary
        ),
        content = content
    )
}
