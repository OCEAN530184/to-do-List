package com.example.todo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.todo.R

/** 토마토 열 가지 색. 카테고리 · 폴더 색을 고를 때도 이 색이 나옵니다. */
val PALETTE: List<Long> = listOf(
    0xFFF0604DL, 0xFFF598A8L, 0xFFF79B45L, 0xFFF7CC4BL, 0xFFB4D45FL,
    0xFF7CC08AL, 0xFF6CC7C4L, 0xFF7FB0E6L, 0xFFAE92DAL, 0xFFA87862L
)

private val TOMATO_FULL = listOf(
    R.drawable.tomato_red,
    R.drawable.tomato_pink,
    R.drawable.tomato_orange,
    R.drawable.tomato_yellow,
    R.drawable.tomato_lime,
    R.drawable.tomato_green,
    R.drawable.tomato_mint,
    R.drawable.tomato_blue,
    R.drawable.tomato_purple,
    R.drawable.tomato_brown
)
private val TOMATO_EMPTY = listOf(
    R.drawable.tomato_red_empty,
    R.drawable.tomato_pink_empty,
    R.drawable.tomato_orange_empty,
    R.drawable.tomato_yellow_empty,
    R.drawable.tomato_lime_empty,
    R.drawable.tomato_green_empty,
    R.drawable.tomato_mint_empty,
    R.drawable.tomato_blue_empty,
    R.drawable.tomato_purple_empty,
    R.drawable.tomato_brown_empty
)

private const val RED_TOMATO = 0

/** 우선순위별 토마토: 1 빨강, 2 주황, 3 연두(덜 익음), 4 갈색(씨앗), 없음 = 노랑 */
fun tomatoOf(priority: Int): Int = when (priority) {
    1 -> RED_TOMATO
    2 -> 2
    3 -> 4
    4 -> 9
    else -> 3
}

/** 고른 색과 가장 비슷한 토마토 (직접 고른 RGB 색도 열 가지 중 하나로) */
fun tomatoFor(color: Long): Int {
    fun ch(c: Long, shift: Int): Int = ((c shr shift) and 0xFF).toInt()
    return PALETTE.indices.minByOrNull { i ->
        listOf(16, 8, 0).sumOf { sh ->
            val d = ch(PALETTE[i], sh) - ch(color, sh)
            d * d
        }
    } ?: RED_TOMATO
}

fun tomatoRes(kind: Int, filled: Boolean): Int = (if (filled) TOMATO_FULL else TOMATO_EMPTY)[kind]

/** filled 가 아니면 속이 빈 토마토 */
@Composable
fun Tomato(kind: Int, modifier: Modifier = Modifier, size: Dp = 20.dp, filled: Boolean = true) {
    Image(
        painter = painterResource(tomatoRes(kind, filled)),
        contentDescription = null,
        modifier = modifier.size(size)
    )
}

private val lineColor: Color
    @Composable get() = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)

/** 앱 전체에서 쓰는 입력창: 흰 바탕에 얇고 둥근 외곽선 */
@Composable
fun AppField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    prefix: (@Composable () -> Unit)? = null,
    singleLine: Boolean = false,
    minLines: Int = 1
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = label,
        placeholder = placeholder,
        trailingIcon = trailingIcon,
        prefix = prefix,
        singleLine = singleLine,
        minLines = minLines,
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = lineColor,
            focusedPlaceholderColor = MaterialTheme.colorScheme.outline,
            unfocusedPlaceholderColor = MaterialTheme.colorScheme.outline
        )
    )
}

/** 채운 버튼 (저장 · 완료 · 추가) */
@Composable
fun AppButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 46.dp),
        enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        content = content
    )
}

/** 흰 바탕에 외곽선만 있는 버튼 (날짜 · 시간 고르기, 보조 동작) */
@Composable
fun AppOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 46.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(1.dp, lineColor),
        content = content
    )
}

/** 체크박스 대신 쓰는 토마토. 다 하면 빨갛게 익습니다. 누르는 영역은 48dp. */
@Composable
fun TomatoCheck(checked: Boolean, kind: Int, onToggle: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() }),
        contentAlignment = Alignment.Center
    ) {
        Tomato(if (checked) RED_TOMATO else kind, size = 28.dp, filled = checked)
    }
}

/**
 * 아래에서 올라오는 창. 앱의 모든 창이 이걸 씁니다.
 * - 처음부터 내용 높이만큼 열려서, 끌어 올리지 않아도 버튼이 보입니다.
 * - dismissible 이면 바깥을 누르거나 아래로 끌어서 닫습니다.
 * - 뒤로가기는 onBack 으로 갑니다.
 */
@Composable
fun AppSheet(
    visible: Boolean,
    dismissible: Boolean,
    onDismiss: () -> Unit,
    onBack: () -> Unit = onDismiss,
    content: @Composable () -> Unit
) {
    BackHandler(enabled = visible) { onBack() }
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.38f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { if (dismissible) onDismiss() }
            )
        }
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it })
        ) {
            SheetSurface(dismissible, onDismiss, content)
        }
    }
}

/** 화면 전체를 쓰는 새 화면. 아래에서 올라오지 않고 바로 바뀌며, 뒤로가기로 닫힙니다. */
@Composable
fun AppPage(visible: Boolean, onBack: () -> Unit, content: @Composable () -> Unit) {
    BackHandler(enabled = visible) { onBack() }
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().padding(top = 8.dp)) { content() }
        }
    }
}

@Composable
private fun SheetSurface(dismissible: Boolean, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    var drag by remember { mutableFloatStateOf(0f) }
    val limit = with(LocalDensity.current) { 110.dp.toPx() }
    val dismiss by rememberUpdatedState(onDismiss)
    // 놓았을 때: 충분히 내렸거나 빠르게 쓸어내렸으면 닫고, 아니면 제자리로
    fun release(velocity: Float) {
        if (drag > limit || (drag > 0f && velocity > 1800f)) dismiss() else drag = 0f
    }

    // 목록을 맨 위까지 올린 뒤 더 끌어내리면 창이 따라 내려옵니다.
    val nested = remember(limit) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (drag <= 0f || available.y >= 0f) return Offset.Zero
                val used = maxOf(available.y, -drag)
                drag += used
                return Offset(0f, used)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                drag += available.y
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (drag <= 0f) return Velocity.Zero
                release(available.y)
                return available
            }
        }
    }

    BoxWithConstraints(contentAlignment = Alignment.BottomCenter) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight * 0.95f)
                .graphicsLayer { translationY = drag }
                .then(if (dismissible) Modifier.nestedScroll(nested) else Modifier),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Column(Modifier.fillMaxWidth()) {
                if (dismissible) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .draggable(
                                orientation = Orientation.Vertical,
                                state = rememberDraggableState { drag = (drag + it).coerceAtLeast(0f) },
                                onDragStopped = { release(it) }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier
                                .width(40.dp)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                    }
                } else {
                    Box(Modifier.height(16.dp))
                }
                content()
            }
        }
    }
}

/** 창 안쪽 틀: 제목은 위에, 버튼(footer)은 아래에 고정되고 가운데만 스크롤됩니다. */
@Composable
fun SheetBody(
    header: @Composable RowScope.() -> Unit,
    footer: (@Composable RowScope.() -> Unit)? = null,
    fill: Boolean = false,
    scroll: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = header
        )
        Column(
            Modifier
                .weight(1f, fill = fill)
                .fillMaxWidth()
                .then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = 18.dp)
                .padding(top = 4.dp, bottom = 14.dp),
            content = content
        )
        if (footer != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = footer
            )
        }
    }
}
