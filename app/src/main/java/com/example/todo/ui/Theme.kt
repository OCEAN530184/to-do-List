package com.example.todo.ui

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.example.todo.R
import com.example.todo.data.Settings

data class AppColors(
    val accent: Color,
    val soft: Color,
    val onAccent: Color,
    val bg: Color,
    val footer: Color,
    val text: Color,
    val point: Color,
    val onPoint: Color,
    val window: Color,
    val windowSolid: Color,
    val card: Color
)

/** 제목용 둥근 글씨 / 본문용 글씨 */
val Jua = FontFamily(Font(R.font.jua))
val Dodum = FontFamily(Font(R.font.gowun_dodum))

private data class Preset(val accent: Color, val soft: Color, val onAccent: Color, val bg: Color, val text: Color)

private fun ov(v: Long): Color? = if (v == 0L) null else Color(v or 0xFF000000L)

private fun lum(c: Color): Float = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue

private fun onColor(c: Color): Color {
    return if (lum(c) > 0.62f) Color(0xFF25282C) else Color.White
}

/** 테마 + 직접 고른 색(배경/푸터/버튼/글자/포인트)을 합친 최종 색 */
fun appColors(s: Settings): AppColors {
    val ink = Color(0xFF25282C)
    val p: Preset = when (s.theme) {
        "GARDEN" -> Preset(Color(0xFFC93A26), Color(0xFFEAF3E2), Color.White, Color(0xFFDCEBD0), Color(0xFF1F3D27))
        "TOMATO" -> Preset(Color(0xFFD94343), Color(0xFFFBE1DA), Color.White, Color(0xFFFFF3C4), Color(0xFF71302A))
        "BLACK" -> Preset(Color(0xFF4B4F56), Color(0xFFECEEF0), Color.White, Color.White, ink)
        "YELLOW" -> Preset(Color(0xFFE5C25A), Color(0xFFFBF4D8), Color(0xFF4A3D10), Color.White, ink)
        "CUSTOM" -> {
            val a = Color(s.customColor or 0xFF000000L)
            Preset(a, lerp(Color.White, a, 0.15f), onColor(a), Color.White, ink)
        }
        else -> Preset(Color(0xFF7DA3D6), Color(0xFFE9F0FA), Color.White, Color.White, ink)
    }
    val bg = ov(s.bgColor) ?: p.bg
    val text = ov(s.textColor) ?: p.text
    val cozy = s.theme == "GARDEN" || s.theme == "TOMATO"   // 색 바탕 + 흰 카드
    val footer = ov(s.footerColor) ?: if (cozy) Color.White else bg
    val btn = ov(s.buttonColor)
    val point = ov(s.pointColor) ?: Color(0xFF4E7F45)
    val accent = btn ?: p.accent
    val soft = if (btn != null) lerp(bg, btn, 0.15f) else p.soft
    val on = if (btn != null) onColor(btn) else p.onAccent
    return AppColors(
        accent, soft, on, bg, footer, text, point, onColor(point),
        window = if (cozy) Color.Transparent else Color.White.copy(alpha = 0.6f),
        windowSolid = if (cozy) Color.White else lerp(bg, Color.White, 0.6f),
        // 바탕이 흰색에 가까우면 카드가 안 보여서 옅은 색을 씁니다.
        card = if (lum(bg) > 0.97f) soft else Color.White
    )
}

private val AppType: Typography = Typography().let { t ->
    fun TextStyle.body() = copy(fontFamily = Dodum)
    fun TextStyle.head() = copy(fontFamily = Jua, fontWeight = FontWeight.Normal)
    t.copy(
        displayLarge = t.displayLarge.head(), displayMedium = t.displayMedium.head(), displaySmall = t.displaySmall.head(),
        headlineLarge = t.headlineLarge.head(), headlineMedium = t.headlineMedium.head(), headlineSmall = t.headlineSmall.head(),
        titleLarge = t.titleLarge.head().copy(fontSize = 23.sp, lineHeight = 29.sp),
        titleMedium = t.titleMedium.head().copy(fontSize = 17.sp, lineHeight = 22.sp),
        titleSmall = t.titleSmall.head().copy(fontSize = 15.sp, lineHeight = 20.sp),
        bodyLarge = t.bodyLarge.body(), bodyMedium = t.bodyMedium.body(), bodySmall = t.bodySmall.body(),
        labelLarge = t.labelLarge.body(), labelMedium = t.labelMedium.body(), labelSmall = t.labelSmall.body()
    )
}

@Composable
fun TodoTheme(settings: Settings, content: @Composable () -> Unit) {
    val c = appColors(settings)
    val variant = lerp(c.bg, c.text, 0.09f)
    val view = LocalView.current
    if (!view.isInEditMode) SideEffect {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            window.statusBarColor = c.bg.toArgb()
            window.navigationBarColor = c.footer.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = lum(c.bg) > 0.5f
                isAppearanceLightNavigationBars = lum(c.footer) > 0.5f
            }
        }
    }
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = c.accent,
            onPrimary = c.onAccent,
            secondary = c.point,
            onSecondary = c.onPoint,
            primaryContainer = c.soft,
            onPrimaryContainer = c.text,
            secondaryContainer = c.soft,
            onSecondaryContainer = c.text,
            background = c.bg,
            onBackground = c.text,
            surface = c.bg,
            onSurface = c.text,
            surfaceVariant = variant,
            onSurfaceVariant = c.text.copy(alpha = 0.8f),
            outline = c.text.copy(alpha = 0.7f),
            outlineVariant = c.text.copy(alpha = 0.12f),
            surfaceContainerLowest = c.card,
            surfaceContainerLow = c.windowSolid,
            surfaceContainer = c.windowSolid,
            surfaceContainerHigh = c.windowSolid,
            surfaceContainerHighest = variant
        ),
        typography = AppType,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(14.dp),
            small = RoundedCornerShape(16.dp),
            medium = RoundedCornerShape(22.dp),
            large = RoundedCornerShape(28.dp),
            extraLarge = RoundedCornerShape(28.dp)
        ),
        content = content
    )
}
