package com.example.todo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.todo.data.Category
import com.example.todo.data.Task
import com.example.todo.domain.completionId
import com.example.todo.domain.doneKey
import com.example.todo.domain.occursOn
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val unitLabels = mapOf("MONTH" to "월", "WEEK" to "주", "DAY" to "일", "NONE" to "무기한")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(vm: TodoViewModel) {
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val done by vm.completions.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()
    val today = remember { LocalDate.now() }
    var showAdd by remember { mutableStateOf(false) }

    fun isDone(t: Task) = completionId(t.id, t.doneKey(today)) in done

    // 완료한 일은 뒤로, 시간 있는 일은 시간순으로 앞에, 나머지는 등록순
    val rows = tasks.filter { it.occursOn(today) }
        .map { it to isDone(it) }
        .sortedWith(compareBy<Pair<Task, Boolean>>({ it.second }, { it.first.time == null }, { it.first.time ?: "" }))
    val open = tasks.filter { it.unit == "NONE" }
        .map { it to isDone(it) }
        .sortedBy { it.second }

    val dayName = today.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.KOREAN)

    Scaffold(
        topBar = { TopAppBar(title = { Text("오늘 · ${today.monthValue}월 ${today.dayOfMonth}일 ($dayName)") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) { Text("+") }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (rows.isEmpty() && open.isEmpty()) {
                item { Text("할 일이 없어요. + 버튼으로 추가해 보세요.", color = MaterialTheme.colorScheme.outline) }
            }
            items(rows, key = { "t${it.first.id}" }) { (task, isDone) ->
                TaskRow(task, isDone, cats.firstOrNull { it.id == task.categoryId },
                    onToggle = { vm.toggle(task, today) }, onDelete = { vm.deleteTask(task) })
            }
            if (open.isNotEmpty()) {
                item {
                    Text("무기한", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp))
                }
                items(open, key = { "n${it.first.id}" }) { (task, isDone) ->
                    TaskRow(task, isDone, cats.firstOrNull { it.id == task.categoryId },
                        onToggle = { vm.toggle(task, today) }, onDelete = { vm.deleteTask(task) })
                }
            }
        }
    }

    if (showAdd) {
        AddDialog(
            today = today,
            categoryId = cats.firstOrNull()?.id ?: 1L,
            onDismiss = { showAdd = false },
            onAdd = { vm.addTask(it); showAdd = false }
        )
    }
}

@Composable
fun TaskRow(task: Task, done: Boolean, cat: Category?, onToggle: () -> Unit, onDelete: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = done, onCheckedChange = { onToggle() })
            Spacer(Modifier.width(4.dp))
            Spacer(Modifier.width(4.dp).height(32.dp).background(Color(cat?.color ?: 0xFFCCCCCCL)))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    task.title,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                    color = if (done) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    listOfNotNull(cat?.name, unitLabels[task.unit], task.time, "${task.priority}순위")
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
            TextButton(onClick = onDelete) { Text("삭제") }
        }
    }
}

@Composable
private fun <T> ChipRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (value, label) ->
            FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(label) })
        }
    }
}

@Composable
fun AddDialog(today: LocalDate, categoryId: Long, onDismiss: () -> Unit, onAdd: (Task) -> Unit) {
    var title by remember { mutableStateOf("") }
    var priority by remember { mutableIntStateOf(1) }
    var unit by remember { mutableStateOf("DAY") }
    var repeat by remember { mutableStateOf(false) }
    var weekdays by remember { mutableIntStateOf(0) }
    var dom by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("") }
    val timeRegex = remember { Regex("^([01]\\d|2[0-3]):[0-5]\\d$") }
    val names = listOf("월", "화", "수", "목", "금", "토", "일")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("새 할 일") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("제목") }, singleLine = true)
                Text("우선순위", style = MaterialTheme.typography.labelMedium)
                ChipRow(listOf(1 to "1순위", 2 to "2순위", 3 to "3순위", 4 to "4순위"), priority) { priority = it }
                Text("단위", style = MaterialTheme.typography.labelMedium)
                ChipRow(listOf("MONTH" to "월", "WEEK" to "주", "DAY" to "일", "NONE" to "무기한"), unit) { unit = it }
                if (unit != "NONE") {
                    Text("방식", style = MaterialTheme.typography.labelMedium)
                    ChipRow(listOf(true to "반복", false to "이번 기간 지정"), repeat) { repeat = it }
                }
                if (unit != "NONE" && repeat) {
                    if (unit == "MONTH") {
                        OutlinedTextField(
                            dom, { dom = it.filter(Char::isDigit).take(2) },
                            label = { Text("매월 며칠 (비우면 매일 표시)") }, singleLine = true
                        )
                    } else {
                        Text("요일 (선택 없으면 매일)", style = MaterialTheme.typography.labelMedium)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            names.forEachIndexed { i, n ->
                                FilterChip(
                                    selected = ((weekdays shr i) and 1) == 1,
                                    onClick = { weekdays = weekdays xor (1 shl i) },
                                    label = { Text(n) }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    time, { time = it.take(5) },
                    label = { Text("시간 (선택, 예: 15:30)") }, singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank() && (time.isBlank() || timeRegex.matches(time)),
                onClick = {
                    val rep = repeat && unit != "NONE"
                    val (s, e) = when {
                        rep || unit == "NONE" -> null to null
                        unit == "WEEK" -> {
                            val mon = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                            mon.toString() to mon.plusDays(6).toString()
                        }
                        unit == "MONTH" ->
                            today.withDayOfMonth(1).toString() to today.withDayOfMonth(today.lengthOfMonth()).toString()
                        else -> today.toString() to today.toString()
                    }
                    onAdd(
                        Task(
                            title = title.trim(),
                            priority = priority,
                            categoryId = categoryId,
                            unit = unit,
                            mode = if (rep) "REPEAT" else "DATE",
                            weekdays = if (rep && unit != "MONTH") weekdays else 0,
                            dayOfMonth = if (rep && unit == "MONTH") (dom.toIntOrNull() ?: 0).coerceIn(0, 31) else 0,
                            startDate = s,
                            endDate = e,
                            time = time.takeIf { it.isNotBlank() }
                        )
                    )
                }
            ) { Text("추가") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } }
    )
}
