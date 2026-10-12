package com.example.todo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.todo.data.Task
import com.example.todo.domain.Data
import com.example.todo.domain.WEEKDAY_NAMES
import com.example.todo.domain.monday
import com.example.todo.domain.occursOn
import java.time.LocalDate

@Composable
fun CalendarScreen(
    data: Data,
    today: LocalDate,
    onDay: (LocalDate) -> Unit,
    onTask: (Task, LocalDate) -> Unit
) {
    var weekMode by remember { mutableStateOf(false) }
    var anchor by remember { mutableStateOf(today) }

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text("캘린더", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            AppChip("월", !weekMode) { weekMode = false }
            Spacer(Modifier.width(6.dp))
            AppChip("주", weekMode) { weekMode = true }
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = {
                anchor = if (weekMode) anchor.minusWeeks(1) else anchor.withDayOfMonth(1).minusMonths(1)
            }) { Text("‹", fontSize = 22.sp) }
            val label = if (weekMode) {
                val m = monday(anchor)
                "${m.monthValue}/${m.dayOfMonth} ~ ${m.plusDays(6).monthValue}/${m.plusDays(6).dayOfMonth}"
            } else "${anchor.year}년 ${anchor.monthValue}월"
            Text(label, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            TextButton(onClick = {
                anchor = if (weekMode) anchor.plusWeeks(1) else anchor.withDayOfMonth(1).plusMonths(1)
            }) { Text("›", fontSize = 22.sp) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            if (weekMode) WeekView(data, anchor, today, onDay, onTask) else MonthView(data, anchor, today, onDay)
        }
    }
}

@Composable
private fun MonthView(data: Data, anchor: LocalDate, today: LocalDate, onDay: (LocalDate) -> Unit) {
    val first = anchor.withDayOfMonth(1)
    val start = monday(first)
    val weeks = ((first.dayOfWeek.value - 1) + first.lengthOfMonth() + 6) / 7
    Row(Modifier.fillMaxWidth()) {
        WEEKDAY_NAMES.forEach {
            Text(
                it,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
    for (w in 0 until weeks) {
        Row(Modifier.fillMaxWidth()) {
            for (i in 0..6) {
                val d = start.plusDays((w * 7 + i).toLong())
                DayCell(d, anchor.monthValue, today, data, Modifier.weight(1f)) { onDay(d) }
            }
        }
    }
}

@Composable
private fun DayCell(d: LocalDate, month: Int, today: LocalDate, data: Data, modifier: Modifier, onClick: () -> Unit) {
    val list = data.sortedForDay(data.tasks.filter { it.occursOn(d) }, d)
    Column(
        modifier
            .padding(1.dp)
            .height(78.dp)
            .alpha(if (d.monthValue == month) 1f else 0.4f)
            .clip(RoundedCornerShape(10.dp))
            .background(if (d == today) MaterialTheme.colorScheme.primaryContainer else Color(0xFFF8F9FA))
            .clickable(onClick = onClick)
            .padding(3.dp)
    ) {
        Text("${d.dayOfMonth}", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        list.take(2).forEach { t ->
            val done = data.isDone(t, d)
            Row(Modifier.padding(top = 1.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(2.dp).height(11.dp).background(Color(data.cat(t.categoryId)?.color ?: 0xFFCCCCCCL)))
                Spacer(Modifier.width(2.dp))
                Text(
                    t.title,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                    color = if (done) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface
                )
            }
        }
        if (list.size > 2) Text("+${list.size - 2}", fontSize = 9.sp, color = MaterialTheme.colorScheme.outline)
    }
}

@Composable
private fun WeekView(
    data: Data,
    anchor: LocalDate,
    today: LocalDate,
    onDay: (LocalDate) -> Unit,
    onTask: (Task, LocalDate) -> Unit
) {
    val mon = monday(anchor)
    for (i in 0..6) {
        val d = mon.plusDays(i.toLong())
        val list = data.sortedForDay(data.tasks.filter { it.occursOn(d) }, d)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 3.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (d == today) MaterialTheme.colorScheme.primaryContainer else Color(0xFFF8F9FA))
                .clickable { onDay(d) }
                .padding(10.dp)
        ) {
            Column(Modifier.width(44.dp)) {
                Text("${d.dayOfMonth}일", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(WEEKDAY_NAMES[i], fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
            }
            Column(Modifier.weight(1f)) {
                if (list.isEmpty()) Text("-", color = MaterialTheme.colorScheme.outline)
                list.forEach { t -> WeekTaskCard(t, d, data, onTask) }
            }
        }
    }
}

@Composable
private fun WeekTaskCard(t: Task, d: LocalDate, data: Data, onTask: (Task, LocalDate) -> Unit) {
    val done = data.isDone(t, d)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp))
            .background(Color.White)
            .clickable { onTask(t, d) }
    ) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(Color(data.cat(t.categoryId)?.color ?: 0xFFCCCCCCL)))
        Column(Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
            Text(
                t.title,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                textDecoration = if (done) TextDecoration.LineThrough else null,
                color = if (done) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface
            )
            if (t.time != null) Text(t.time, fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
            data.subsOf(t).forEach { s ->
                Text(
                    (if (s.done) "☑ " else "☐ ") + s.text,
                    fontSize = 12.sp,
                    textDecoration = if (s.done) TextDecoration.LineThrough else null,
                    color = MaterialTheme.colorScheme.outline
                )
            }
            data.memosOf(t).forEach { m ->
                Text(
                    "📝 " + m.text.replace("\n", " ").take(80) + (if (m.text.length > 80) "…" else ""),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}
