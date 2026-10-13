package com.example.todo.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.todo.data.Settings

data class AppColors(
    val accent: Color,
    val soft: Color,
    val onAccent: Color,
    val bg: Color,
    val footer: Color,
    val text: Color
)

private fun ov(v: Long): Color? = if (v == 0L) null else Color(v or 0xFF000000L)

private fun onColor(c: Color): Color {
    val lum = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
    return if (lum > 0.62f) Color(0xFF25282C) else Color.White
}

/** 테마 + 직접 고른 색(배경/푸터/버튼/글자)을 합친 최종 색 */
fun appColors(s: Settings): AppColors {
    val bg = ov(s.bgColor) ?: Color.White
    val text = ov(s.textColor) ?: Color(0xFF25282C)
    val footer = ov(s.footerColor) ?: bg
    val btn = ov(s.buttonColor)
    val preset: Triple<Color, Color, Color> = when (s.theme) {
        "BLACK" -> Triple(Color(0xFF4B4F56), Color(0xFFECEEF0), Color.White)
        "YELLOW" -> Triple(Color(0xFFE5C25A), Color(0xFFFBF4D8), Color(0xFF4A3D10))
        "CUSTOM" -> {
            val a = Color(s.customColor or 0xFF000000L)
            Triple(a, lerp(Color.White, a, 0.15f), onColor(a))
        }
        else -> Triple(Color(0xFF7DA3D6), Color(0xFFE9F0FA), Color.White)
    }
    val accent = btn ?: preset.first
    val soft = if (btn != null) lerp(bg, btn, 0.15f) else preset.second
    val on = if (btn != null) onColor(btn) else preset.third
    return AppColors(accent, soft, on, bg, footer, text)
}

@Composable
fun TodoTheme(settings: Settings, content: @Composable () -> Unit) {
    val c = appColors(settings)
    val variant = lerp(c.bg, c.text, 0.06f)
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = c.accent,
            onPrimary = c.onAccent,
            primaryContainer = c.soft,
            onPrimaryContainer = c.text,
            secondaryContainer = c.soft,
            onSecondaryContainer = c.text,
            background = c.bg,
            onBackground = c.text,
            surface = c.bg,
            onSurface = c.text,
            surfaceVariant = variant,
            onSurfaceVariant = c.text.copy(alpha = 0.65f),
            outline = c.text.copy(alpha = 0.5f),
            outlineVariant = c.text.copy(alpha = 0.12f),
            surfaceContainerLowest = c.bg,
            surfaceContainerLow = c.bg,
            surfaceContainer = c.bg,
            surfaceContainerHigh = c.bg,
            surfaceContainerHighest = variant
        ),
        content = content
    )
}
