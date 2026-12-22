package com.example.todo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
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
    onToggle: (Task, LocalDate) -> Unit,
    onAdd: (LocalDate) -> Unit
) {
    var weekMode by rememberSaveable { mutableStateOf(false) }
    var anchor by rememberSaveable { mutableStateOf(selected) }
    val toToday = { anchor = today; onSelect(today) }
    val current by rememberUpdatedState(anchor)
    val sel by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    val moveMonth = remember { { n: Long -> anchor = current.withDayOfMonth(1).plusMonths(n) } }
    // 주를 넘기면 같은 요일이 선택된 채로 넘어갑니다.
    val moveWeek = remember {
        { n: Long ->
            val d = sel.plusWeeks(n)
            anchor = d
            select(d)
        }
    }
    val pick: (LocalDate) -> Unit = { d -> onSelect(d); anchor = d }

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        CalHeader(weekMode, anchor, if (weekMode) moveWeek else moveMonth, toToday)
        ModeTabs(weekMode) { w ->
            weekMode = w
            anchor = selected
        }
        if (!weekMode) {
            MonthGrid(data, anchor, today, selected, pick, Modifier.weight(1f).swipePages(moveMonth))
            DayCard(data, selected, today, onTask, onToggle, onAdd, Modifier.weight(1f))
        } else {
            WeekStrip(data, anchor, today, selected, pick, Modifier.swipePages(moveWeek))
            DayCard(data, selected, today, onTask, onToggle, onAdd, Modifier.weight(1f))
        }
    }
}

@Composable
private fun CalHeader(weekMode: Boolean, anchor: LocalDate, onMove: (Long) -> Unit, onToday: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        ArrowButton("‹", "이전") { onMove(-1) }
        val label = if (weekMode) {
            val m = weekStart(anchor)
            val e = m.plusDays(6)
            if (m.month == e.month) "${m.monthValue}월 ${m.dayOfMonth}일~${e.dayOfMonth}일"
            else "${m.monthValue}월 ${m.dayOfMonth}일~${e.monthValue}월 ${e.dayOfMonth}일"
        } else "${anchor.year}년 ${anchor.monthValue}월"
        // 달이 바뀌는 주처럼 긴 제목은 끝을 줄여서 버튼과 겹치지 않게 합니다.
        Text(
            label,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        ArrowButton("›", "다음") { onMove(1) }
        Spacer(Modifier.weight(0.01f))
        AppChip("오늘", false, onClick = onToday)
    }
}

@Composable
private fun ArrowButton(text: String, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(text, fontSize = 24.sp, color = MaterialTheme.colorScheme.primary) }
}

/** 월간 / 주간 탭. 고른 탭이 아래 달력과 이어져 보입니다. */
@Composable
private fun ModeTabs(weekMode: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        listOf(false to "월간", true to "주간").forEach { (w, label) ->
            val on = w == weekMode
            Box(
                Modifier
                    .width(96.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .background(if (on) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.surfaceVariant)
                    .selectable(selected = on, role = Role.Tab) { onChange(w) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    fontSize = 15.sp,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
                )
            }
            Spacer(Modifier.width(4.dp))
        }
    }
}

/** 한 주 7칸. 칸마다 날짜와 그날 할 일(최대 3개)이 보이고, 누르면 아래에 그날 목록이 나옵니다. */
@Composable
private fun WeekStrip(
    data: Data,
    anchor: LocalDate,
    today: LocalDate,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier
) {
    val start = weekStart(anchor)
    val line = MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            CAL_DAYS.forEachIndexed { i, n ->
                Text(
                    n,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp,
                    color = if (i == 0) RED else MaterialTheme.colorScheme.outline
                )
            }
        }
        HorizontalDivider(color = line)
        Row(Modifier.fillMaxWidth().height(112.dp)) {
            for (i in 0..6) {
                val d = start.plusDays(i.toLong())
                if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(line))
                WeekCell(d, today, d == selected, data, Modifier.weight(1f).fillMaxHeight()) { onSelect(d) }
            }
        }
    }
}

@Composable
private fun WeekCell(d: LocalDate, today: LocalDate, isSel: Boolean, data: Data, modifier: Modifier, onClick: () -> Unit) {
    val list = data.sortedForDay(data.tasks.filter { it.occursOn(d) }, d)
    Column(
        modifier
            .background(if (isSel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .selectable(selected = isSel, onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (d == today) MaterialTheme.colorScheme.primary else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "${d.dayOfMonth}",
                fontSize = 15.sp,
                fontWeight = if (d == today || isSel) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    d == today -> MaterialTheme.colorScheme.onPrimary
                    d.dayOfWeek == DayOfWeek.SUNDAY -> RED
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
        }
        Spacer(Modifier.height(4.dp))
        list.take(3).forEach { t ->
            val done = data.isDone(t, d)
            Text(
                t.title,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                textDecoration = if (done) TextDecoration.LineThrough else null,
                color = if (done) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 2.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(data.cat(t.categoryId)?.color ?: 0xFFCCCCCCL).copy(alpha = 0.35f))
                    .padding(horizontal = 2.dp)
            )
        }
        if (list.size > 3) Text("+${list.size - 3}", fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
    }
}

/** 선택한 날의 할 일 카드 (월간 · 주간 공통) */
@Composable
private fun DayCard(
    data: Data,
    day: LocalDate,
    today: LocalDate,
    onTask: (Task, LocalDate) -> Unit,
    onToggle: (Task, LocalDate) -> Unit,
    onAdd: (LocalDate) -> Unit,
    modifier: Modifier
) {
    val list = data.sortedForDay(data.onDay(day), day)
    val line = MaterialTheme.colorScheme.outline
    Column(
        modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .verticalScroll(rememberScrollState())
            .padding(start = 12.dp, end = 16.dp, top = 16.dp, bottom = 88.dp)
    ) {
        Row(Modifier.padding(start = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(longDate(day), style = MaterialTheme.typography.titleMedium)
            if (day == today) {
                Spacer(Modifier.width(8.dp))
                Text(
                    "오늘",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
        if (list.isEmpty()) {
            Text(
                "할 일이 없어요",
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp)
            )
        }
        list.forEach { t ->
            TaskRow(t, data, day, today, onToggle = { onToggle(t, day) }, onClick = { onTask(t, day) })
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        // 점선 상자: 이 날짜로 새 할 일 쓰기
        Box(
            Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, top = 12.dp)
                .height(50.dp)
                .clip(RoundedCornerShape(16.dp))
                .drawBehind {
                    drawRoundRect(
                        color = line.copy(alpha = 0.5f),
                        cornerRadius = CornerRadius(16.dp.toPx()),
                        style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
                    )
                }
                .clickable { onAdd(day) },
            contentAlignment = Alignment.Center
        ) {
            Text("+ 이 날에 할 일 추가", fontSize = 15.sp, color = MaterialTheme.colorScheme.outline)
        }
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
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .padding(bottom = 4.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            CAL_DAYS.forEachIndexed { i, n ->
                Text(
                    n,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp,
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
