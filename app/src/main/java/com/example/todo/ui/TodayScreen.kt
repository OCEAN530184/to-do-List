package com.example.todo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.todo.R
import com.example.todo.data.Settings
import com.example.todo.data.Task
import com.example.todo.domain.Data
import com.example.todo.domain.TIME_ORDER
import com.example.todo.domain.WEEKDAY_NAMES
import com.example.todo.domain.dayName
import com.example.todo.domain.isOverdue
import com.example.todo.domain.occursOn
import com.example.todo.domain.weekStart
import java.time.LocalDate

/** 그 날의 할 일 (무기한 제외). 시간 있는 일 → 나머지, 끝낸 일은 설정에 따라 아래로 */
fun dayTasks(data: Data, d: LocalDate, settings: Settings): List<Task> {
    val list = data.tasks.filter { it.occursOn(d) }.sortedWith(TIME_ORDER)
    return if (settings.doneToBottom) list.sortedBy { if (data.isDone(it, d)) 1 else 0 } else list
}

/** 오늘 기준으로 끝내지 못하고 날짜가 지난 할 일 */
fun lateTasks(data: Data, today: LocalDate): List<Task> =
    data.tasks.filter { isOverdue(it, null, data.isDone(it, today), today) }

fun dayTitle(d: LocalDate, today: LocalDate): String = when (d) {
    today -> "오늘"
    today.plusDays(1) -> "내일"
    today.minusDays(1) -> "어제"
    else -> "${d.monthValue}월 ${d.dayOfMonth}일 ${dayName(d)}요일"
}

@Composable
fun TodayScreen(
    data: Data,
    today: LocalDate,
    selected: LocalDate,
    settings: Settings,
    onSelect: (LocalDate) -> Unit,
    onPickMonth: () -> Unit,
    onToggle: (Task, LocalDate) -> Unit,
    onOpen: (Task, LocalDate) -> Unit,
    onAllToday: (List<Task>) -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit
) {
    val tasks = dayTasks(data, selected, settings)
    val late = if (selected == today) lateTasks(data, today) else emptyList()
    val left = tasks.count { !data.isDone(it, selected) }

    Column(Modifier.fillMaxSize()) {
        // 큰 날짜 머리: 누르면 달력이 열립니다.
        Row(
            Modifier.fillMaxWidth().padding(start = 22.dp, end = 10.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Row(
                Modifier.weight(1f).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                    .clickable(onClickLabel = "달력 열기", onClick = onPickMonth),
                verticalAlignment = Alignment.Bottom
            ) {
                Text("${selected.dayOfMonth}", fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 52.sp, lineHeight = 52.sp)
                Column(Modifier.padding(start = 12.dp, bottom = 6.dp)) {
                    Text("${selected.monthValue}월 · ${dayName(selected)}요일", fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
                    Text(
                        "할 일 $left" + (if (late.isNotEmpty()) " · 밀린 일 ${late.size}" else ""),
                        fontSize = 13.sp, color = MUTED, maxLines = 1
                    )
                }
            }
            if (selected != today) SmallTextButton("오늘로", ACCENT) { onSelect(today) }
            IconBtn(R.drawable.ic_search, "검색", onClick = onSearch)
            IconBtn(R.drawable.ic_gear, "설정", onClick = onSettings)
        }
        InkRule()
        WeekStrip(selected, today, data, onSelect)
        Box(Modifier.fillMaxWidth().height(1.dp).background(LINE))

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 96.dp)) {
            if (late.isNotEmpty()) {
                SectionTitle("밀린 일", LATE, top = 12.dp) { SmallTextButton("모두 오늘로", LATE) { onAllToday(late) } }
                late.forEach { t -> TaskLine(t, today, data, { onToggle(t, today) }, { onOpen(t, today) }, late = lateLabel(t, today)) }
            }
            SectionTitle(dayTitle(selected, today), top = if (late.isEmpty()) 12.dp else 20.dp)
            if (tasks.isEmpty()) {
                Text(
                    if (selected == today) "오늘 할 일이 없어요.\n아래 + 로 적어 보세요." else "이 날은 할 일이 없어요.",
                    fontSize = 14.sp, color = MUTED, lineHeight = 22.sp, modifier = Modifier.padding(vertical = 16.dp)
                )
            }
            tasks.forEach { t -> TaskLine(t, selected, data, { onToggle(t, selected) }, { onOpen(t, selected) }) }
            if ((tasks + late).any { it.priority > 0 }) DotLegend()
        }
    }
}

@Composable
fun DotLegend() {
    Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically) { Dots(1); Text(" 중요", fontSize = 12.sp, color = MUTED) }
        Row(verticalAlignment = Alignment.CenterVertically) { Dots(2); Text(" 아주 중요", fontSize = 12.sp, color = MUTED) }
    }
}

/** 한 주 날짜 줄. 옆으로 밀면 지난주 · 다음 주 */
@Composable
private fun WeekStrip(selected: LocalDate, today: LocalDate, data: Data, onSelect: (LocalDate) -> Unit) {
    val first = weekStart(selected)
    var drag by remember { mutableFloatStateOf(0f) }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .pointerInput(selected) {
                detectHorizontalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragEnd = {
                        if (drag < -80f) onSelect(selected.plusWeeks(1))
                        else if (drag > 80f) onSelect(selected.minusWeeks(1))
                        drag = 0f
                    },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        drag += amount
                    }
                )
            }
    ) {
        for (i in 0..6) {
            val d = first.plusDays(i.toLong())
            val on = d == selected
            val has = data.tasks.any { it.occursOn(d) && !data.isDone(it, d) }
            Column(
                Modifier.weight(1f).heightIn(min = 52.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                    .clickable(onClickLabel = "${d.monthValue}월 ${d.dayOfMonth}일") { onSelect(d) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(dayName(d), fontSize = 11.sp, color = MUTED)
                Text(
                    "${d.dayOfMonth}",
                    fontFamily = Serif,
                    fontSize = 16.sp,
                    fontWeight = if (d == today) FontWeight.Bold else FontWeight.Normal,
                    color = if (on) ACCENT else INK,
                    textDecoration = if (on) TextDecoration.Underline else TextDecoration.None
                )
                Box(Modifier.padding(top = 2.dp).size(4.dp).clip(CircleShape).background(if (has && !on) FAINT else Color.Transparent))
            }
        }
    }
}

/** 달력 한 달. 고른 날은 검은 동그라미, 오늘은 테두리 */
@Composable
fun MonthCalendar(selected: LocalDate?, today: LocalDate, data: Data?, onPick: (LocalDate) -> Unit) {
    var month by remember { mutableStateOf((selected ?: today).withDayOfMonth(1)) }
    val first = weekStart(month)
    val cells = ((java.time.temporal.ChronoUnit.DAYS.between(first, month).toInt()) + month.lengthOfMonth() + 6) / 7
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBtn(R.drawable.ic_back, "지난달", INK) { month = month.minusMonths(1) }
            Text(
                "${month.year}년 ${month.monthValue}월",
                fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f)
            )
            IconBtn(R.drawable.ic_forward, "다음 달", INK) { month = month.plusMonths(1) }
        }
        Row(Modifier.fillMaxWidth()) {
            for (i in 0..6) {
                val d = first.plusDays(i.toLong())
                Text(
                    WEEKDAY_NAMES[d.dayOfWeek.value - 1], fontSize = 12.sp, textAlign = TextAlign.Center,
                    color = if (d.dayOfWeek.value == 7) ACCENT else MUTED, modifier = Modifier.weight(1f)
                )
            }
        }
        for (w in 0 until cells) Row(Modifier.fillMaxWidth()) {
            for (i in 0..6) {
                val d = first.plusDays((w * 7 + i).toLong())
                val inMonth = d.month == month.month
                val on = d == selected
                Box(Modifier.weight(1f).height(44.dp), contentAlignment = Alignment.Center) {
                    if (inMonth) Column(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (on) INK else Color.Transparent)
                            .then(if (d == today && !on) Modifier.border(1.dp, INK, CircleShape) else Modifier)
                            .clickable { onPick(d) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            "${d.dayOfMonth}", fontSize = 15.sp,
                            color = when {
                                on -> Color.White
                                d.dayOfWeek.value == 7 -> ACCENT
                                else -> INK
                            }
                        )
                        val has = data != null && data.tasks.any { it.occursOn(d) && !data.isDone(it, d) }
                        Box(Modifier.size(4.dp).clip(CircleShape).background(if (has) (if (on) Color.White else FAINT) else Color.Transparent))
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

