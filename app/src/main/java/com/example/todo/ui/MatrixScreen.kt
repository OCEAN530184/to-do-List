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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.todo.data.Task
import com.example.todo.domain.Data
import com.example.todo.domain.QUADRANTS
import com.example.todo.domain.TIME_ORDER
import com.example.todo.domain.longDate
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
    val none = quadrantTasks(data, 0, today)
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(
            longDate(today),
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(start = 6.dp)
        )
        // 우선순위를 안 정한 일은 네 칸에 안 들어가서, 있을 때만 여기에 따로 알려줍니다.
        if (none.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .clickable { onQuadrant(0) }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Tomato(tomatoOf(0), size = 20.dp)
                Spacer(Modifier.width(8.dp))
                Text("우선순위 없는 할 일 ${none.size}개", fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text("›", fontSize = 20.sp, color = MaterialTheme.colorScheme.outline)
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (r in 0..1) {
                Row(
                    Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (c in 0..1) {
                        val p = r * 2 + c + 1
                        Tile(p, lists[p - 1], data, today, Modifier.weight(1f).fillMaxHeight()) { onQuadrant(p) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Tile(p: Int, tasks: List<Task>, data: Data, today: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    BoxWithConstraints(
        modifier
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        // 칸 높이에 들어가는 만큼 보여주고, 넘치면 마지막 줄은 "+n개 더"
        val itemH = 48.dp
        val room = maxHeight - 32.dp
        val fit = (room / itemH).toInt().coerceAtLeast(1)
        val show = if (tasks.size <= fit) tasks.size
        else ((room - 20.dp) / itemH).toInt().coerceAtLeast(1)
        Column {
            Row(Modifier.fillMaxWidth().height(26.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    QUADRANTS[p - 1],
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text("${tasks.size}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.outline)
            }
            Spacer(Modifier.height(6.dp))
            if (tasks.isEmpty()) Text("비어 있어요", fontSize = 13.sp, color = MaterialTheme.colorScheme.outline)
            tasks.take(show).forEach { t ->
                // 시간 · 하위 작업 · 노트 중 먼저 있는 것 한 줄만
                val subLine = t.time
                    ?: data.subsOf(t).firstOrNull { !data.subIsDone(t, it, today) }?.text
                    ?: data.memosOf(t).firstOrNull()?.text
                Row(Modifier.fillMaxWidth().height(itemH)) {
                    Tomato(tomatoOf(p), size = 18.dp)
                    Spacer(Modifier.width(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.title, fontSize = 15.sp, lineHeight = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (subLine != null) {
                            Text(
                                subLine.replace("\n", " "),
                                fontSize = 13.sp,
                                lineHeight = 17.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }
            }
            if (tasks.size > show) {
                Text("+${tasks.size - show}개 더", fontSize = 13.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}
