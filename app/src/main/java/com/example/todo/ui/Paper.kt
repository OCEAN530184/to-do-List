package com.example.todo.ui

import android.app.Activity
import android.app.TimePickerDialog
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.example.todo.R
import com.example.todo.data.Settings
import java.time.LocalTime

// ---------- 색 · 글씨: 흰 종이에 검은 잉크, 빨간 점 하나

val PAPER = Color.White
val INK = Color(0xFF2E2A26)
val MUTED = Color(0xFF6E665E)
val FAINT = Color(0xFFA39A94)
val LINE = Color(0xFFE8E3DB)
val BOX = Color(0xFF8C8378)
val ACCENT = Color(0xFFC4432F)
val LATE = Color(0xFFA85410)
val SOFT = Color(0xFFF6F3EE)

/** 본문: 고운 돋움 / 제목: 휴대폰의 명조(바탕) 글씨 */
val Dodum = FontFamily(Font(R.font.gowun_dodum))
val Serif: FontFamily = FontFamily.Serif

private val AppType: Typography = Typography().let { t ->
    fun TextStyle.body() = copy(fontFamily = Dodum)
    fun TextStyle.head() = copy(fontFamily = Serif, fontWeight = FontWeight.Bold)
    t.copy(
        displayLarge = t.displayLarge.head(), displayMedium = t.displayMedium.head(), displaySmall = t.displaySmall.head(),
        headlineLarge = t.headlineLarge.head(), headlineMedium = t.headlineMedium.head(), headlineSmall = t.headlineSmall.head(),
        titleLarge = t.titleLarge.head().copy(fontSize = 22.sp, lineHeight = 28.sp),
        titleMedium = t.titleMedium.head().copy(fontSize = 17.sp, lineHeight = 23.sp),
        titleSmall = t.titleSmall.head().copy(fontSize = 15.sp, lineHeight = 20.sp),
        bodyLarge = t.bodyLarge.body(), bodyMedium = t.bodyMedium.body(), bodySmall = t.bodySmall.body(),
        labelLarge = t.labelLarge.body(), labelMedium = t.labelMedium.body(), labelSmall = t.labelSmall.body()
    )
}

@Composable
fun TodoTheme(settings: Settings, content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) SideEffect {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            window.statusBarColor = PAPER.toArgb()
            window.navigationBarColor = PAPER.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = true
                isAppearanceLightNavigationBars = true
            }
        }
    }
    // 설정의 글씨 크기: 휴대폰 글씨 크기에 곱해서 씁니다.
    val d = LocalDensity.current
    val scaled = Density(d.density, d.fontScale * settings.fontScale.coerceIn(80, 130) / 100f)
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = INK,
            onPrimary = Color.White,
            secondary = ACCENT,
            onSecondary = Color.White,
            primaryContainer = SOFT,
            onPrimaryContainer = INK,
            secondaryContainer = SOFT,
            onSecondaryContainer = INK,
            background = PAPER,
            onBackground = INK,
            surface = PAPER,
            onSurface = INK,
            surfaceVariant = SOFT,
            onSurfaceVariant = MUTED,
            outline = MUTED,
            outlineVariant = LINE,
            surfaceContainerLowest = PAPER,
            surfaceContainerLow = PAPER,
            surfaceContainer = PAPER,
            surfaceContainerHigh = PAPER,
            surfaceContainerHighest = SOFT
        ),
        typography = AppType,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(6.dp),
            small = RoundedCornerShape(8.dp),
            medium = RoundedCornerShape(12.dp),
            large = RoundedCornerShape(16.dp),
            extraLarge = RoundedCornerShape(16.dp)
        )
    ) {
        CompositionLocalProvider(LocalDensity provides scaled) { content() }
    }
}

// ---------- 작은 조각들

/** 중요도 점: 1 = ● 중요, 2 = ●● 아주 중요 */
@Composable
fun Dots(n: Int, modifier: Modifier = Modifier) {
    if (n <= 0) return
    Row(modifier.padding(start = 4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(n.coerceAtMost(2)) { Box(Modifier.size(7.dp).clip(CircleShape).background(ACCENT)) }
    }
}

@Composable
fun PIcon(id: Int, modifier: Modifier = Modifier, tint: Color = MUTED, size: Dp = 22.dp) {
    Icon(painterResource(id), contentDescription = null, modifier = modifier.size(size), tint = tint)
}

/** 네모 체크칸. 누르는 자리는 44dp */
@Composable
fun CheckBox(checked: Boolean, label: String, size: Dp = 20.dp, onToggle: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .selectable(selected = checked, role = Role.Checkbox, onClick = onToggle)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) { CheckMark(checked, size) }
}

@Composable
fun CheckMark(checked: Boolean, size: Dp = 20.dp) {
    if (checked) Box(
        Modifier.size(size).clip(RoundedCornerShape(4.dp)).background(INK),
        contentAlignment = Alignment.Center
    ) { PIcon(R.drawable.ic_check, tint = Color.White, size = size * 0.75f) }
    else Box(Modifier.size(size).border(1.6.dp, BOX, RoundedCornerShape(4.dp)))
}

/** 점선 한 줄 */
@Composable
fun Dashed(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(1.dp)) {
        drawLine(
            color = LINE,
            start = Offset(0f, 0f),
            end = Offset(size.width, 0f),
            strokeWidth = 2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
        )
    }
}

/** 제목 아래 굵은 잉크 줄 */
@Composable
fun InkRule() {
    Box(Modifier.fillMaxWidth().height(1.5.dp).background(INK))
}

@Composable
fun IconBtn(id: Int, label: String, tint: Color = MUTED, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { PIcon(id, tint = tint) }
}

/** 큰 제목 머리: 작은 설명 + 명조 제목 + 오른쪽 버튼들 + 굵은 줄 */
@Composable
fun BigHeader(title: String, small: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 22.dp, end = 12.dp, top = 18.dp, bottom = 8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Column(Modifier.weight(1f)) {
                if (small != null) Text(small, fontSize = 13.sp, color = MUTED, maxLines = 1)
                Text(title, fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 28.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            actions()
        }
        InkRule()
    }
}

/** 뒤로 + 제목 (+ 오른쪽 버튼) */
@Composable
fun BackHeader(title: String, onBack: () -> Unit, rule: Boolean = true, action: @Composable RowScope.() -> Unit = {}) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 8.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBtn(R.drawable.ic_back, "뒤로", INK, onBack)
            Text(
                title, fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 22.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 4.dp)
            )
            action()
        }
        if (rule) InkRule()
    }
}

/** 명조 소제목 (밀린 일 / 오늘 / 공부 …) */
@Composable
fun SectionTitle(text: String, color: Color = INK, top: Dp = 18.dp, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = top).heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = color, modifier = Modifier.weight(1f))
        trailing()
    }
}

/** 작은 글씨 버튼 (모두 오늘로 · 수정 …) */
@Composable
fun SmallTextButton(text: String, color: Color = MUTED, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, fontSize = 13.sp, color = color, maxLines = 1) }
}

/** 둥근 테두리 버튼 (수정) */
@Composable
fun PillButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp)).border(1.dp, INK, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, fontSize = 14.sp, maxLines = 1) }
}

/** 아래 버튼: filled = 검은 바탕, 아니면 테두리 */
@Composable
fun BarButton(text: String, modifier: Modifier, filled: Boolean = false, faint: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .then(if (filled) Modifier.background(if (enabled) INK else LINE) else Modifier.border(1.dp, if (faint) LINE else INK, shape))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 15.sp, color = if (filled) Color.White else if (faint) MUTED else INK, maxLines = 1)
    }
}

/** 고르기 칩 (오늘 · 내일 · 보통 · 중요 …) */
@Composable
fun Chip(text: String, selected: Boolean, dots: Int = 0, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .heightIn(min = 36.dp)
            .clip(shape)
            .then(if (selected) Modifier.background(INK) else Modifier.border(BorderStroke(1.dp, LINE), shape))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, fontSize = 13.sp, color = if (selected) Color.White else MUTED, maxLines = 1)
        if (dots > 0) Dots(dots)
    }
}

/** 칩 묶음: 넘치면 다음 줄로 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ChipRow(content: @Composable RowScope.() -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) { content() }
}

/** 아이콘 · 이름 · 값이 한 줄 (날짜 · 반복 · 알림 · 카테고리) */
@Composable
fun ValueRow(icon: Int, label: String, value: String, valueColor: Color = MUTED, onClick: () -> Unit) {
    Column {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PIcon(icon)
            Text(label, fontSize = 15.sp, maxLines = 1, modifier = Modifier.padding(start = 14.dp, end = 12.dp))
            Spacer(Modifier.weight(1f))
            Text(value, fontSize = 15.sp, color = valueColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Dashed()
    }
}

/** 하나 고르는 목록의 한 줄 (창 안에서 씀) */
@Composable
fun OptionRow(
    label: String,
    selected: Boolean = false,
    right: String? = null,
    color: Color = INK,
    icon: Int? = null,
    sub: String? = null,
    onClick: () -> Unit
) {
    Column {
        Row(
            Modifier.fillMaxWidth().selectable(selected = selected, role = Role.Button, onClick = onClick).heightIn(min = 52.dp)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) PIcon(icon, tint = if (color == INK) MUTED else color, modifier = Modifier.padding(end = 14.dp))
            Column(Modifier.weight(1f)) {
                Text(label, fontSize = 16.sp, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (sub != null) Text(sub, fontSize = 13.sp, color = MUTED)
            }
            if (selected) PIcon(R.drawable.ic_check, tint = ACCENT, size = 20.dp)
            else if (right != null) Text(right, fontSize = 13.sp, color = MUTED, maxLines = 1)
        }
        Dashed()
    }
}

/** 테두리 없는 글칸 */
@Composable
fun PlainField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 16.sp,
    family: FontFamily = Dodum,
    bold: Boolean = false,
    singleLine: Boolean = true,
    color: Color = INK,
    strike: Boolean = false
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        textStyle = TextStyle(
            fontFamily = family, fontSize = size, color = color, lineHeight = size * 1.5f,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            textDecoration = if (strike) TextDecoration.LineThrough else TextDecoration.None
        ),
        cursorBrush = SolidColor(INK),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(hint, fontSize = size, fontFamily = family, color = FAINT, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
                inner()
            }
        }
    )
}

/** 얇은 테두리 글칸 (새 카테고리 이름 · 검색) */
@Composable
fun BoxField(value: String, onValueChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    Box(
        modifier.heightIn(min = 46.dp).border(1.dp, LINE, RoundedCornerShape(8.dp)).padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart
    ) { PlainField(value, onValueChange, hint, size = 15.sp) }
}

// ---------- 창

/**
 * 아래에서 올라오는 창. 바깥을 누르거나 뒤로가기를 누르면 닫힙니다.
 */
@Composable
fun PaperSheet(visible: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BackHandler(enabled = visible) { onDismiss() }
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x611E1914))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() }
            )
        }
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it })
        ) {
            Surface(
                Modifier.fillMaxWidth().heightIn(max = 640.dp),
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                color = PAPER
            ) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, bottom = 20.dp)) {
                    Box(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.width(36.dp).height(4.dp).clip(CircleShape).background(LINE))
                    }
                    content()
                }
            }
        }
    }
}

/** 창 제목: 굵은 명조 + 옆에 작은 글씨 */
@Composable
fun SheetTitle(title: String, small: String? = null) {
    Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.Bottom) {
        Text(title, fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        if (small != null) Text(small, fontSize = 13.sp, color = MUTED, modifier = Modifier.padding(start = 6.dp, bottom = 1.dp))
    }
}

/** 이름 하나 쓰는 작은 창 (카테고리 · 폴더 이름) */
@Composable
fun NameDialog(title: String, initial: String, confirm: String = "저장", onDismiss: () -> Unit, onDelete: (() -> Unit)? = null, onDone: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PAPER,
        shape = RoundedCornerShape(14.dp),
        title = { Text(title, fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column {
                BoxField(name, { name = it.replace("\n", "") }, "이름", Modifier.fillMaxWidth())
                if (onDelete != null) Box(Modifier.padding(top = 8.dp)) { SmallTextButton("삭제하기", ACCENT, onDelete) }
            }
        },
        dismissButton = { SmallTextButton("취소", MUTED, onDismiss) },
        confirmButton = { SmallTextButton(confirm, if (name.isBlank()) FAINT else INK) { if (name.isNotBlank()) onDone(name.trim()) } }
    )
}

/** 정말 할지 한 번 묻는 창 */
@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PAPER,
        shape = RoundedCornerShape(14.dp),
        title = { Text(title, fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = { Text(text, fontSize = 15.sp, color = MUTED) },
        dismissButton = { SmallTextButton("취소", MUTED, onDismiss) },
        confirmButton = { SmallTextButton(confirm, ACCENT, onConfirm) }
    )
}

/** 화면 전체를 덮는 새 화면 */
@Composable
fun FullPage(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxSize(), color = PAPER) {
        Column(Modifier.fillMaxSize(), content = content)
    }
}

// ---------- 시간

fun pickTime(ctx: Context, initial: String?, onPick: (String) -> Unit) {
    val t = initial?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: LocalTime.of(9, 0)
    TimePickerDialog(ctx, { _, h, m -> onPick("%02d:%02d".format(h, m)) }, t.hour, t.minute, false).show()
}

/** 15:00 → 오후 3:00 */
fun timeLabel(t: String): String {
    val v = runCatching { LocalTime.parse(t) }.getOrNull() ?: return t
    val h = if (v.hour % 12 == 0) 12 else v.hour % 12
    return (if (v.hour < 12) "오전 " else "오후 ") + "%d:%02d".format(h, v.minute)
}
