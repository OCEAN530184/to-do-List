package com.example.todo.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.todo.R
import com.example.todo.data.SubTask
import com.example.todo.data.Task
import com.example.todo.domain.Data
import com.example.todo.domain.isOverdue
import com.example.todo.domain.unitLabel
import java.time.LocalDate
import java.time.LocalTime
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

val RED = Color(0xFFC62F2F)

/** 기한이 지난 할 일 표시 (삭제 · 1순위 빨강과 겹치지 않게 갈색 주황) */
val LATE = Color(0xFFA85410)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppChip(label: String, selected: Boolean, dotColor: Long? = null, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = if (dotColor != null) {
            { Tomato(tomatoFor(dotColor), size = 18.dp) }
        } else null,
        shape = RoundedCornerShape(14.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.White,
            labelColor = MaterialTheme.colorScheme.onSurface,
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
        ),
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f))
    )
}

/** 칩 묶음. 기본은 줄바꿈이라 옆으로 밀지 않아도 다 보이고, 개수가 많은 곳만 wrap = false (옆으로 밀기) */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipRow(wrap: Boolean = true, content: @Composable RowScope.() -> Unit) {
    if (wrap) FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) { content() }
    else Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
fun EmptyText(text: String = "할 일이 없어요") {
    Text(
        text,
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
        fontSize = 14.sp
    )
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text,
        fontSize = 13.sp,
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier.padding(top = 14.dp, bottom = 4.dp)
    )
}

/** 목록 안에서 하위 작업을 체크하고 접는 일. MainScreen 이 채워 줍니다. */
class SubActions(val folded: Set<Long>, val onToggle: (Task, SubTask, LocalDate) -> Unit, val onFold: (Long) -> Unit)

val LocalSubActions = compositionLocalOf { SubActions(emptySet(), { _, _, _ -> }, {}) }

/** 하위 작업이 이보다 많으면 접을 수 있습니다. */
private const val FOLD_OVER = 3

@Composable
private fun SubList(task: Task, subs: List<SubTask>, date: LocalDate, data: Data) {
    val actions = LocalSubActions.current
    val foldable = subs.size > FOLD_OVER
    val folded = foldable && task.id in actions.folded
    Column(Modifier.fillMaxWidth().padding(start = 44.dp, bottom = 6.dp)) {
        if (foldable) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClickLabel = if (folded) "펼치기" else "접기") { actions.onFold(task.id) }
                    .heightIn(min = 40.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "하위 작업 ${subs.count { data.subIsDone(task, it, date) }}/${subs.size}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.weight(1f)
                )
                Text(if (folded) "펼치기 ▾" else "접기 ▴", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
            }
        }
        if (!folded) subs.forEach { s ->
            val sd = data.subIsDone(task, s, date)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .toggleable(value = sd, role = Role.Checkbox, onValueChange = { actions.onToggle(task, s, date) })
                    .heightIn(min = 40.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Tomato(if (sd) tomatoOf(1) else tomatoOf(task.priority), size = 20.dp, filled = sd)
                Spacer(Modifier.width(8.dp))
                Text(
                    s.text,
                    fontSize = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (sd) TextDecoration.LineThrough else null,
                    color = if (sd) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

/** date: 날짜 문맥(캘린더/날짜 탭), null이면 오늘 기준. showSubs = false 면 하위 작업은 개수만 */
@Composable
fun TaskRow(
    task: Task,
    data: Data,
    date: LocalDate?,
    today: LocalDate,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    extra: String? = null,
    showSubs: Boolean = true
) {
    val done = data.isDone(task, date ?: today)
    val overdue = isOverdue(task, date, done, today)
    val cat = data.cat(task.categoryId)
    val subs = data.subsOf(task)
    val memos = data.memosOf(task)
    val meta = listOfNotNull(
        extra,
        cat?.name,
        task.unitLabel(),
        task.time,
        if (subs.isNotEmpty() && !showSubs) "☑${subs.count { data.subIsDone(task, it, date ?: today) }}/${subs.size}" else null
    ).joinToString(" · ")

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TomatoCheck(done, tomatoOf(task.priority), onToggle)
            Spacer(Modifier.width(4.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    task.title,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                    color = when {
                        done -> MaterialTheme.colorScheme.outline
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(Color(cat?.color ?: 0xFFCCCCCCL)))
                    Spacer(Modifier.width(5.dp))
                    if (overdue) Text("기한 지남 · ", fontSize = 13.sp, color = LATE, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    Text(
                        meta,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
        if (showSubs && subs.isNotEmpty()) SubList(task, subs, date ?: today, data)
        // 노트는 줄마다 두 줄까지만, 뒷부분은 잘립니다.
        if (memos.isNotEmpty()) Column(Modifier.fillMaxWidth().padding(start = 52.dp, end = 8.dp, bottom = 8.dp)) {
            memos.forEach { m ->
                Row(Modifier.padding(top = 2.dp)) {
                    Icon(
                        painterResource(R.drawable.ic_nav_memo),
                        contentDescription = "노트",
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(top = 2.dp).size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        m.text.trim().replace("\n", " "),
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    }
}

fun pickDate(ctx: Context, initial: LocalDate, onPick: (LocalDate) -> Unit) {
    DatePickerDialog(
        ctx,
        { _, y, m, d -> onPick(LocalDate.of(y, m + 1, d)) },
        initial.year, initial.monthValue - 1, initial.dayOfMonth
    ).show()
}

fun pickTime(ctx: Context, initial: String?, onPick: (String) -> Unit) {
    val t = initial?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: LocalTime.of(9, 0)
    TimePickerDialog(
        ctx,
        { _, h, m -> onPick("%02d:%02d".format(h, m)) },
        t.hour, t.minute, true
    ).show()
}


/**
 * 길게 눌러서 끌면 순서를 바꿀 수 있는 목록.
 * 하위 작업 때문에 줄마다 높이가 달라서 실제 높이를 재어 씁니다. 놓으면 onReorder 로 새 순서가 전달됩니다.
 */
@Composable
fun ReorderColumn(
    items: List<Task>,
    enabled: Boolean,
    onReorder: (List<Task>) -> Unit,
    rowContent: @Composable (Task) -> Unit
) {
    val heights = remember { mutableStateMapOf<Long, Int>() }
    val haptic = LocalHapticFeedback.current
    var pending by remember { mutableStateOf<List<Long>?>(null) }
    val shown = pending?.let { ids ->
        ids.mapNotNull { id -> items.firstOrNull { it.id == id } }.takeIf { it.size == items.size }
    } ?: items
    val current by rememberUpdatedState(shown)
    val reorder by rememberUpdatedState(onReorder)
    var dragId by remember { mutableStateOf<Long?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val from = shown.indexOfFirst { it.id == dragId }

    /** 끌고 있는 줄의 끝이 다른 줄의 가운데를 넘으면 그 자리로 들어갑니다. */
    fun targetOf(list: List<Task>, f: Int): Int {
        fun h(i: Int): Float = (heights[list[i].id] ?: 0).toFloat()
        var t = f
        var edge = 0f
        if (offset > 0f) {
            for (i in f + 1..list.lastIndex) {
                if (offset < edge + h(i) / 2) break
                edge += h(i)
                t = i
            }
        } else {
            for (i in f - 1 downTo 0) {
                if (-offset < edge + h(i) / 2) break
                edge += h(i)
                t = i
            }
        }
        return t
    }
    val to = if (from < 0) -1 else targetOf(shown, from)
    val dragPx = if (from < 0) 0f else (heights[shown[from].id] ?: 0).toFloat()

    LaunchedEffect(pending) {
        if (pending != null) {
            delay(700)
            pending = null
        }
    }

    Column {
        shown.forEachIndexed { i, t ->
            val shift = when {
                from < 0 -> 0f
                i == from -> offset
                from < to && i in (from + 1)..to -> -dragPx
                from > to && i in to until from -> dragPx
                else -> 0f
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .onSizeChanged { heights[t.id] = it.height }
                    .zIndex(if (i == from) 1f else 0f)
                    .graphicsLayer { translationY = shift }
                    .background(if (i == from) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
                    .pointerInput(enabled, t.id) {
                        if (enabled) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    dragId = t.id
                                    offset = 0f
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    offset += amount.y
                                },
                                onDragEnd = {
                                    val list = current
                                    val f = list.indexOfFirst { it.id == dragId }
                                    if (f >= 0) {
                                        val target = targetOf(list, f)
                                        if (target != f) {
                                            val m = list.toMutableList()
                                            val x = m.removeAt(f)
                                            m.add(target, x)
                                            pending = m.map { it.id }
                                            reorder(m)
                                        }
                                    }
                                    dragId = null
                                    offset = 0f
                                },
                                onDragCancel = {
                                    dragId = null
                                    offset = 0f
                                }
                            )
                        }
                    }
            ) {
                Column {
                    rowContent(t)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun ChannelSlider(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.width(20.dp))
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = 0f..255f,
            modifier = Modifier.weight(1f)
        )
        Text("$value", modifier = Modifier.width(34.dp), textAlign = TextAlign.End, fontSize = 13.sp)
    }
}

/** R, G, B 슬라이더와 HEX 입력으로 색을 고르는 창. 결과는 0xFFRRGGBB 형태의 Long */
@Composable
fun RgbPickerDialog(initial: Long, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    val c0 = Color(initial or 0xFF000000L)
    var r by remember { mutableIntStateOf((c0.red * 255).roundToInt()) }
    var g by remember { mutableIntStateOf((c0.green * 255).roundToInt()) }
    var b by remember { mutableIntStateOf((c0.blue * 255).roundToInt()) }
    var hex by remember { mutableStateOf("%02X%02X%02X".format(r, g, b)) }
    fun sync() {
        hex = "%02X%02X%02X".format(r, g, b)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("RGB 색상") },
        text = {
            Column {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(r, g, b))
                )
                Spacer(Modifier.height(8.dp))
                ChannelSlider("R", r) { r = it; sync() }
                ChannelSlider("G", g) { g = it; sync() }
                ChannelSlider("B", b) { b = it; sync() }
                AppField(
                    value = hex,
                    onValueChange = { v ->
                        val h = v.uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                        hex = h
                        if (h.length == 6) {
                            r = h.substring(0, 2).toInt(16)
                            g = h.substring(2, 4).toInt(16)
                            b = h.substring(4, 6).toInt(16)
                        }
                    },
                    label = { Text("HEX") },
                    prefix = { Text("#") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = { CancelButton(onClick = onDismiss) },
        confirmButton = {
            AppButton(onClick = {
                onPick(0xFF000000L or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong())
            }) { Text("저장") }
        }
    )
}


/** 취소 버튼: 초록(포인트 색) 배경 + 흰 글씨 */
@Composable
fun CancelButton(text: String = "취소", modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 46.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary
        )
    ) { Text(text) }
}

/** 1~31일 중 여러 날을 고르는 격자. mask 의 bit0 = 1일 */
@Composable
fun DayGrid(mask: Int, onToggle: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (r in 0 until 5) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (c in 0..6) {
                    val day = r * 7 + c + 1
                    if (day <= 31) {
                        val on = ((mask shr (day - 1)) and 1) == 1
                        Box(
                            Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onToggle(day) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "$day",
                                fontSize = 13.sp,
                                color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    } else {
                        Spacer(Modifier.weight(1f).height(40.dp))
                    }
                }
            }
        }
    }
}
