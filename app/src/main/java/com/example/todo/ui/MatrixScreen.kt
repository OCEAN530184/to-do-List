package com.example.todo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.todo.data.Task
import com.example.todo.domain.Data
import com.example.todo.domain.QUADRANTS
import com.example.todo.domain.TIME_ORDER
import java.time.LocalDate

/** 오늘 해야 할 일(오늘 해당하는 일 + 끝나지 않은 무기한 할 일, 무기한은 맨 뒤) 중 우선순위 p 인 것 */
fun quadrantTasks(data: Data, p: Int, today: LocalDate): List<Task> =
    data.onDay(today)
        .filter { it.priority == p && !data.isDone(it, today) }
        .sortedWith(TIME_ORDER)
        .sortedBy { it.unit == "NONE" }

@Composable
fun MatrixScreen(data: Data, today: LocalDate, onQuadrant: (Int) -> Unit) {
    val lists = (1..4).map { quadrantTasks(data, it, today) }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("오늘의 할일", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(12.dp))
        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (r in 0..1) {
                Row(
                    Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (c in 0..1) {
                        val p = r * 2 + c + 1
                        Tile(p, lists[p - 1], data, Modifier.weight(1f).fillMaxHeight()) { onQuadrant(p) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Tile(p: Int, tasks: List<Task>, data: Data, modifier: Modifier, onClick: () -> Unit) {
    BoxWithConstraints(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        // 칸마다 최대 3개. 칸이 작으면 들어가는 만큼만 보여주고 나머지는 "+n개"
        val itemH = 46.dp
        val capacity = ((maxHeight - 26.dp - 20.dp) / itemH).toInt().coerceAtLeast(1)
        val show = minOf(3, capacity, tasks.size)
        Column {
            Row(Modifier.fillMaxWidth().height(22.dp)) {
                Text("$p. ${QUADRANTS[p - 1]}", fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("${tasks.size}", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
            }
            Spacer(Modifier.height(4.dp))
            tasks.take(show).forEach { t ->
                // 하위 작업 또는 메모는 한 줄만
                val subLine = data.subsOf(t).firstOrNull { !it.done }?.let { "☐ " + it.text }
                    ?: data.memosOf(t).firstOrNull()?.let { "📝 " + it.text }
                Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                    Text(t.title, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (subLine != null) {
                        Text(
                            subLine.replace("\n", " "),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }
            if (tasks.size > show) {
                Text("… +${tasks.size - show}개", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}
