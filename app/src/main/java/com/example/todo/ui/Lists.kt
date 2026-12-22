package com.example.todo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.todo.R
import com.example.todo.data.Task
import com.example.todo.domain.Data
import com.example.todo.domain.isRepeat
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 메모의 체크 항목. 본문에서 "☐ " 나 "☑ " 로 시작하는 줄이 체크 항목입니다.
 * 나머지 줄은 그냥 글(내용)입니다.
 */
object Checklist {
    const val OPEN = "☐ "
    const val DONE = "☑ "

    data class Item(val line: Int, val text: String, val done: Boolean)

    fun items(body: String): List<Item> = body.split("\n").mapIndexedNotNull { i, l ->
        when {
            l.startsWith(OPEN) -> Item(i, l.removePrefix(OPEN), false)
            l.startsWith(DONE) -> Item(i, l.removePrefix(DONE), true)
            else -> null
        }
    }

    /** 체크 항목을 뺀 나머지 글 */
    fun text(body: String): String =
        body.split("\n").filterNot { it.startsWith(OPEN) || it.startsWith(DONE) }.joinToString("\n").trim()

    fun toggle(body: String, line: Int): String {
        val lines = body.split("\n").toMutableList()
        if (line !in lines.indices) return body
        val l = lines[line]
        lines[line] = when {
            l.startsWith(OPEN) -> DONE + l.removePrefix(OPEN)
            l.startsWith(DONE) -> OPEN + l.removePrefix(DONE)
            else -> l
        }
        return lines.joinToString("\n")
    }

    /** 내용 글 + 체크 항목을 본문 하나로 */
    fun build(text: String, items: List<Pair<String, Boolean>>): String {
        val checks = items.filter { it.first.isNotBlank() }.map { (if (it.second) DONE else OPEN) + it.first.trim() }
        return (listOf(text.trim()).filter { it.isNotEmpty() } + checks).joinToString("\n")
    }
}

/** 밀린 날짜: 어제 / 12월 21일 · 2일 지남 */
fun lateLabel(t: Task, today: LocalDate): String? {
    val e = (t.endDate ?: t.startDate)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
    val n = ChronoUnit.DAYS.between(e, today)
    return when {
        n <= 0 -> null
        n == 1L -> "어제"
        else -> "${e.monthValue}월 ${e.dayOfMonth}일 · ${n}일 지남"
    }
}

/**
 * 할 일 한 줄: 체크칸 · 제목(+중요도 점) · 작은 설명 · 시간
 * 끝낸 일은 체크칸이 채워지고 제목에 줄이 그어집니다.
 */
@Composable
fun TaskLine(
    task: Task,
    date: LocalDate,
    data: Data,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    late: String? = null,
    showCategory: Boolean = true,
    handle: Boolean = false
) {
    val done = data.isDone(task, date)
    val subs = data.subsOf(task)
    val subDone = subs.count { data.subIsDone(task, it, date) }
    val note = data.memosOf(task).firstOrNull()?.text?.lineSequence()?.firstOrNull { it.isNotBlank() }
    val parts = listOfNotNull(
        late,
        if (showCategory) data.cat(task.categoryId)?.name else null,
        if (task.isRepeat()) "반복" else null,
        if (subs.isNotEmpty()) "하위 작업 $subDone/${subs.size}" else null,
        note
    )
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(onClick = onOpen),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CheckBox(done, if (done) "완료 취소" else "완료", onToggle = onToggle)
            Column(Modifier.weight(1f).padding(start = 4.dp, top = 6.dp, bottom = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        task.title,
                        fontSize = 16.sp,
                        color = if (done) FAINT else INK,
                        textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!done) Dots(task.priority)
                }
                if (!done && parts.isNotEmpty()) Text(
                    parts.joinToString(" · "),
                    fontSize = 13.sp,
                    color = if (late != null) LATE else MUTED,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val time = task.time
            if (time != null && !done) Text(timeLabel(time), fontSize = 13.sp, color = MUTED, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
            if (handle) Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                PIcon(R.drawable.ic_drag, tint = Color(0xFFB5ADA3), size = 18.dp)
            }
        }
        Dashed()
    }
}

/**
 * 길게 눌러서 끌면 순서가 바뀌는 목록. 줄마다 높이가 달라도 됩니다.
 * 놓으면 onReorder 로 새 순서가 전달됩니다.
 */
@Composable
fun <T> ReorderList(
    items: List<T>,
    key: (T) -> Long,
    onReorder: (List<T>) -> Unit,
    row: @Composable (T) -> Unit
) {
    val heights = remember { mutableStateMapOf<Long, Int>() }
    val haptic = LocalHapticFeedback.current
    var pending by remember { mutableStateOf<List<Long>?>(null) }
    val shown = pending?.let { ids ->
        ids.mapNotNull { id -> items.firstOrNull { key(it) == id } }.takeIf { it.size == items.size }
    } ?: items
    val current by rememberUpdatedState(shown)
    val reorder by rememberUpdatedState(onReorder)
    var dragId by remember { mutableStateOf<Long?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val from = shown.indexOfFirst { key(it) == dragId }

    fun targetOf(list: List<T>, f: Int): Int {
        fun h(i: Int): Float = (heights[key(list[i])] ?: 0).toFloat()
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
    val dragPx = if (from < 0) 0f else (heights[key(shown[from])] ?: 0).toFloat()

    LaunchedEffect(pending) {
        if (pending != null) {
            delay(700)
            pending = null
        }
    }

    Column {
        shown.forEachIndexed { i, item ->
            val id = key(item)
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
                    .onSizeChanged { heights[id] = it.height }
                    .zIndex(if (i == from) 1f else 0f)
                    .graphicsLayer { translationY = shift }
                    .background(if (i == from) SOFT else Color.Transparent)
                    .pointerInput(id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                dragId = id
                                offset = 0f
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                offset += amount.y
                            },
                            onDragEnd = {
                                val list = current
                                val f = list.indexOfFirst { key(it) == dragId }
                                if (f >= 0) {
                                    val target = targetOf(list, f)
                                    if (target != f) {
                                        val m = list.toMutableList()
                                        val x = m.removeAt(f)
                                        m.add(target, x)
                                        pending = m.map(key)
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
            ) { row(item) }
        }
    }
}
