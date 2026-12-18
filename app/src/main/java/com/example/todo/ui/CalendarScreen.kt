package com.example.todo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.todo.data.Task
import com.example.todo.domain.Data
import com.example.todo.domain.longDate
import com.example.todo.domain.weekStart
import com.example.todo.domain.occursOn
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.abs

// 캘린더는 일요일부터 시작합니다.
private val CAL_DAYS = listOf("일", "월", "화", "수", "목", "금", "토")

/** 좌우로 쓸어 넘기기: 왼쪽으로 쓸면 다음(+1), 오른쪽으로 쓸면 이전(-1) */
private fun Modifier.swipePages(onMove: (Long) -> Unit): Modifier = pointerInput(onMove) {
    var sum = 0f
    detectHorizontalDragGestures(
        onDragStart = { sum = 0f },
        onDragEnd = { if (abs(sum) > 60.dp.toPx()) onMove(if (sum < 0f) 1L else -1L) }
    ) { change, amount ->
        change.consume()
        sum += amount
    }
}

@Composable
fun CalendarScreen(
    data: Data,
    today: LocalDate,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
    onTask: (Task, LocalDate) -> Unit,
    onToggle: (Task, LocalDate) -> Unit
) {
    var weekMode by rememberSaveable { mutableStateOf(false) }
    var anchor by rememberSaveable { mutableStateOf(selected) }
    val toToday = { anchor = today; onSelect(today) }
    val current by rememberUpdatedState(anchor)
    val moveMonth = remember { { n: Long -> anchor = current.withDayOfMonth(1).plusMonths(n) } }
    val moveWeek = remember { { n: Long -> anchor = current.plusWeeks(n) } }

    Column(Modifier.fillMaxSize()) {
        if (!weekMode) {
            // 위 절반: 요일/날짜만 있는 달력 (할 일이 있으면 태그 색 점 최대 3개)
            Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 6.dp)) {
                CalHeader(false, anchor, { weekMode = it }, { anchor = it }, toToday)
                MonthGrid(
                    data, anchor, today, selected, { d -> onSelect(d); anchor = d },
                    Modifier.weight(1f).swipePages(moveMonth)
                )
            }
            // 아래 절반: 선택한 날짜(기본 오늘)의 할 일
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 16.dp, top = 14.dp, bottom = 88.dp)
            ) {
                val list = data.sortedForDay(data.onDay(selected), selected)
                Text(
                    longDate(selected),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 8.dp)
                )
                if (list.isEmpty()) EmptyText("새 할 일을 만들려면 + 를 누르세요")
                list.forEach { t ->
                    TaskRow(t, data, selected, today, onToggle = { onToggle(t, selected) }, onClick = { onTask(t, selected) })
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        } else {
            Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp)) {
                CalHeader(true, anchor, { weekMode = it }, { anchor = it }, toToday)
                Column(Modifier.weight(1f).swipePages(moveWeek).verticalScroll(rememberScrollState()).padding(bottom = 88.dp)) {
                    WeekView(data, anchor, today, onTask)
                }
            }
        }
    }
}

@Composable
private fun CalHeader(
    weekMode: Boolean,
    anchor: LocalDate,
    onWeekMode: (Boolean) -> Unit,
    onAnchor: (LocalDate) -> Unit,
    onToday: () -> Unit
) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = {
            onAnchor(if (weekMode) anchor.minusWeeks(1) else anchor.withDayOfMonth(1).minusMonths(1))
        }) { Text("‹", fontSize = 22.sp) }
        val label = if (weekMode) {
            val m = weekStart(anchor)
            "${m.monthValue}/${m.dayOfMonth} ~ ${m.plusDays(6).monthValue}/${m.plusDays(6).dayOfMonth}"
        } else "${anchor.year}년 ${anchor.monthValue}월"
        Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        TextButton(onClick = {
            onAnchor(if (weekMode) anchor.plusWeeks(1) else anchor.withDayOfMonth(1).plusMonths(1))
        }) { Text("›", fontSize = 22.sp) }
        Spacer(Modifier.weight(1f))
        AppChip("오늘", false, onClick = onToday)
        Spacer(Modifier.width(6.dp))
        AppChip("월", !weekMode) { onWeekMode(false) }
        Spacer(Modifier.width(6.dp))
        AppChip("주", weekMode) { onWeekMode(true) }
    }
}

@Composable
private fun MonthGrid(
    data: Data,
    anchor: LocalDate,
    today: LocalDate,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier
) {
    val first = anchor.withDayOfMonth(1)
    val start = weekStart(first)
    val weeks = ((first.dayOfWeek.value % 7) + first.lengthOfMonth() + 6) / 7
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            CAL_DAYS.forEachIndexed { i, n ->
                Text(
                    n,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize = 12.sp,
                    color = if (i == 0) RED else MaterialTheme.colorScheme.outline
                )
            }
        }
        for (w in 0 until weeks) {
            Row(Modifier.fillMaxWidth().weight(1f)) {
                for (i in 0..6) {
                    val d = start.plusDays((w * 7 + i).toLong())
                    DateCell(d, anchor.monthValue, today, selected, data, Modifier.weight(1f).fillMaxHeight()) { onSelect(d) }
                }
            }
        }
    }
}

@Composable
private fun DateCell(
    d: LocalDate,
    month: Int,
    today: LocalDate,
    selected: LocalDate,
    data: Data,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val isSel = d == selected
    // 태그(카테고리) 색상별로 최대 3개
    val dots = data.tasks.filter { it.occursOn(d) }
        .map { it.categoryId }
        .distinct()
        .take(3)
        .map { data.cat(it)?.color ?: 0xFFCCCCCCL }
    Column(
        modifier
            .alpha(if (d.monthValue == month) 1f else 0.4f)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (isSel) MaterialTheme.colorScheme.primary else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "${d.dayOfMonth}",
                fontSize = 14.sp,
                fontWeight = if (isSel || d == today) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    isSel -> MaterialTheme.colorScheme.onPrimary
                    d.dayOfWeek == DayOfWeek.SUNDAY -> RED
                    d == today -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
        }
        Row(
            Modifier.height(8.dp).padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            dots.forEach { c -> Box(Modifier.size(5.dp).clip(CircleShape).background(Color(c))) }
        }
    }
}

@Composable
private fun WeekView(data: Data, anchor: LocalDate, today: LocalDate, onTask: (Task, LocalDate) -> Unit) {
    val start = weekStart(anchor)
    for (i in 0..6) {
        val d = start.plusDays(i.toLong())
        val list = data.sortedForDay(data.tasks.filter { it.occursOn(d) }, d)
        val sundayRed = d.dayOfWeek == DayOfWeek.SUNDAY
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .then(if (d == today) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(22.dp)) else Modifier)
                .padding(12.dp)
        ) {
            Column(Modifier.width(42.dp)) {
                Text(
                    "${d.dayOfMonth}일",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    lineHeight = 17.sp,
                    color = if (sundayRed) RED else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    CAL_DAYS[i],
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    color = if (sundayRed) RED else MaterialTheme.colorScheme.outline
                )
            }
            Column(Modifier.weight(1f)) {
                if (list.isEmpty()) Text("-", color = MaterialTheme.colorScheme.outline)
                list.forEach { t -> WeekTaskCard(t, d, data, onTask) }
            }
        }
    }
    // 무기한 할 일은 끝나기 전까지 항상 맨 뒤에 한 번 보여줍니다.
    val open = data.tasks.filter { it.unit == "NONE" && !data.isDone(it, start) }
    if (open.isNotEmpty()) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .padding(12.dp)
        ) {
            Text("무기한", fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(bottom = 4.dp))
            open.forEach { t -> WeekTaskCard(t, start, data, onTask) }
        }
    }
}

@Composable
private fun WeekTaskCard(t: Task, d: LocalDate, data: Data, onTask: (Task, LocalDate) -> Unit) {
    val done = data.isDone(t, d)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 3.dp)
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable { onTask(t, d) }
    ) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(Color(data.cat(t.categoryId)?.color ?: 0xFFCCCCCCL)))
        Column(Modifier.padding(horizontal = 8.dp, vertical = 3.dp)) {
            Text(
                t.title,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                textDecoration = if (done) TextDecoration.LineThrough else null,
                color = if (done) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface
            )
            if (t.time != null) {
                Text(t.time, fontSize = 11.sp, lineHeight = 14.sp, color = MaterialTheme.colorScheme.outline)
            }
            data.subsOf(t).forEach { s ->
                Text(
                    (if (s.done) "☑ " else "☐ ") + s.text,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    textDecoration = if (s.done) TextDecoration.LineThrough else null,
                    color = MaterialTheme.colorScheme.outline
                )
            }
            data.memosOf(t).forEach { m ->
                Text(
                    "📝 " + m.text.replace("\n", " ").take(80) + (if (m.text.length > 80) "…" else ""),
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}
