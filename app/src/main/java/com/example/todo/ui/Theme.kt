package com.example.todo.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.todo.data.Settings

data class AppColors(val accent: Color, val soft: Color, val onAccent: Color)

fun appColors(s: Settings): AppColors = appColors(s.theme, s.customColor)

fun appColors(theme: String, custom: Long): AppColors = when (theme) {
    "BLACK" -> AppColors(Color(0xFF4B4F56), Color(0xFFECEEF0), Color.White)
    "YELLOW" -> AppColors(Color(0xFFE5C25A), Color(0xFFFBF4D8), Color(0xFF4A3D10))
    "CUSTOM" -> {
        val accent = Color(custom or 0xFF000000L)
        val lum = 0.299f * accent.red + 0.587f * accent.green + 0.114f * accent.blue
        AppColors(
            accent,
            lerp(Color.White, accent, 0.15f),
            if (lum > 0.62f) Color(0xFF25282C) else Color.White
        )
    }
    else -> AppColors(Color(0xFF7DA3D6), Color(0xFFE9F0FA), Color.White)
}

@Composable
fun TodoTheme(settings: Settings, content: @Composable () -> Unit) {
    val c = appColors(settings)
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = c.accent,
            onPrimary = c.onAccent,
            primaryContainer = c.soft,
            onPrimaryContainer = Color(0xFF25282C),
            secondaryContainer = c.soft,
            onSecondaryContainer = Color(0xFF25282C),
            background = Color.White,
            surface = Color.White,
            surfaceVariant = Color(0xFFF4F6F8),
            outline = Color(0xFF8A9099),
            outlineVariant = Color(0xFFE7E9EC)
        ),
        content = content
    )
}
