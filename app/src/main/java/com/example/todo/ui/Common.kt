package com.example.todo.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.todo.data.Task
import com.example.todo.domain.Data
import com.example.todo.domain.isOverdue
import com.example.todo.domain.unitLabel
import java.time.LocalDate
import java.time.LocalTime

val RED = Color(0xFFE07070)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppChip(label: String, selected: Boolean, dotColor: Long? = null, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 13.sp) },
        leadingIcon = if (dotColor != null) {
            { Box(Modifier.size(8.dp).clip(CircleShape).background(Color(dotColor))) }
        } else null,
        shape = RoundedCornerShape(10.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color(0xFFF2F4F6),
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
        ),
        border = null
    )
}

@Composable
fun ChipRow(content: @Composable RowScope.() -> Unit) {
    Row(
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
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier.padding(top = 14.dp, bottom = 4.dp)
    )
}

/** date: 날짜 문맥(캘린더/날짜 탭), null이면 오늘 기준 */
@Composable
fun TaskRow(
    task: Task,
    data: Data,
    date: LocalDate?,
    today: LocalDate,
    onToggle: () -> Unit,
    onClick: () -> Unit
) {
    val done = data.isDone(task, date ?: today)
    val overdue = isOverdue(task, date, done, today)
    val cat = data.cat(task.categoryId)
    val subs = data.subsOf(task)
    val memos = data.memosOf(task)
    val meta = listOfNotNull(
        cat?.name,
        task.unitLabel(),
        task.time,
        if (subs.isNotEmpty()) "☑${subs.count { it.done }}/${subs.size}" else null,
        if (memos.isNotEmpty()) "📝${memos.size}" else null
    ).joinToString(" · ")

    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = done, onCheckedChange = { onToggle() })
        Box(Modifier.width(3.dp).height(30.dp).background(Color(cat?.color ?: 0xFFCCCCCCL)))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                task.title,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (done) TextDecoration.LineThrough else null,
                color = when {
                    done -> MaterialTheme.colorScheme.outline
                    overdue -> RED
                    else -> MaterialTheme.colorScheme.onSurface
                },
                fontWeight = if (overdue) androidx.compose.ui.text.font.FontWeight.SemiBold else null
            )
            Text(
                meta,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.outline
            )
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
