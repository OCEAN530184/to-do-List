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
import com.example.todo.data.Settings
import com.example.todo.data.Task
import com.example.todo.domain.Data
import com.example.todo.domain.QUADRANTS
import com.example.todo.domain.TIME_ORDER
import java.time.LocalDate

data class MatrixFilter(val unit: String = "", val catId: Long? = null) {
    fun matches(t: Task, defaultCat: Long?): Boolean = when (unit) {
        "" -> true
        "TAG" -> t.categoryId == (catId ?: defaultCat)
        else -> t.unit == unit
    }
}

@Composable
fun MatrixScreen(
    data: Data,
    settings: Settings,
    filter: MatrixFilter,
    onFilter: (MatrixFilter) -> Unit,
    today: LocalDate,
    onQuadrant: (Int) -> Unit
) {
    val defCat = data.cats.firstOrNull()?.id
    val lists = (1..4).map { p ->
        data.tasks
            .filter { it.priority == p && !data.isDone(it, today) && filter.matches(it, defCat) }
            .sortedWith(TIME_ORDER)
    }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(
            (if (settings.name.isNotBlank()) settings.name + "님의 " else "") + "아이젠하워 매트릭스",
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(Modifier.height(8.dp))
        ChipRow {
            listOf("" to "전체", "DAY" to "일", "WEEK" to "주", "MONTH" to "월", "TAG" to "태그").forEach { (v, l) ->
                AppChip(l, filter.unit == v) { onFilter(filter.copy(unit = v)) }
            }
        }
        if (filter.unit == "TAG") {
            ChipRow {
                data.cats.forEach { c ->
                    AppChip(c.name, (filter.catId ?: defCat) == c.id, dotColor = c.color) {
                        onFilter(filter.copy(catId = c.id))
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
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
        val itemH = 40.dp
        // 머리글 영역을 뺀 나머지에 들어갈 수 있는 개수만큼만 보여주고, 넘치면 "+n개"
        val capacity = ((maxHeight - 26.dp) / itemH).toInt().coerceAtLeast(0)
        val show = if (tasks.size > capacity) (capacity - 1).coerceAtLeast(0) else tasks.size
        Column {
            Row(Modifier.fillMaxWidth().height(22.dp)) {
                Text("$p. ${QUADRANTS[p - 1]}", fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("${tasks.size}", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
            }
            Spacer(Modifier.height(4.dp))
            tasks.take(show).forEach { t ->
                Column(Modifier.fillMaxWidth().height(itemH)) {
                    Text(t.title, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val memo = data.memosOf(t).firstOrNull()?.text
                    if (memo != null) {
                        Text(
                            memo.replace("\n", " "),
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
