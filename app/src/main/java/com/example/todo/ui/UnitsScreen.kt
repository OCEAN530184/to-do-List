package com.example.todo.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.todo.data.Task
import com.example.todo.domain.Data
import com.example.todo.domain.QUADRANTS
import com.example.todo.domain.WEEKDAY_NAMES
import com.example.todo.domain.monday
import com.example.todo.domain.occursInRange
import com.example.todo.domain.occursOn
import java.time.LocalDate

@Composable
fun UnitsScreen(
    data: Data,
    today: LocalDate,
    onOpen: (Task, LocalDate?) -> Unit,
    onToggle: (Task, LocalDate) -> Unit,
    onReorder: (List<Task>) -> Unit
) {
    var sub by remember { mutableIntStateOf(0) }          // 0 우선순위, 1 태그, 2 날짜
    var completed by remember { mutableStateOf(false) }   // 우선순위/태그 탭: 할 일 / 완료한 일
    var unit by remember { mutableStateOf("DAY") }        // 날짜 탭: MONTH WEEK DAY NONE
    var ref by remember { mutableStateOf(today) }
    var query by remember { mutableStateOf("") }
    var catFilter by remember { mutableStateOf<Long?>(null) }
    var sort by remember { mutableStateOf("") }           // ""(등록순), NAME, PRIO
    var showTools by remember { mutableStateOf(false) }

    val toolsActive = query.isNotBlank() || catFilter != null || sort != ""
    // 끌어서 순서 바꾸기는 "등록순"일 때만 (완료한 일 목록 제외)
    val canDrag = sort == "" && !(sub < 2 && completed)

    fun view(list: List<Task>, ctx: LocalDate): List<Task> {
        var l = list.filter { t ->
            (query.isBlank() || t.title.contains(query, true) || data.memosOf(t).any { it.text.contains(query, true) }) &&
                (catFilter == null || t.categoryId == catFilter)
        }
        // 등록순 = data.tasks 의 기본 순서 (가장 나중에 등록/이동한 것이 위)
        l = when {
            sort == "NAME" -> l.sortedBy { it.title }
            sort == "PRIO" -> l.sortedBy { it.priority }
            sub < 2 && completed -> l.sortedByDescending { it.lastDoneAt }
            else -> l
        }
        return l.sortedBy { data.isDone(it, ctx) }   // 완료한 일은 뒤로 (안정 정렬)
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).padding(top = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("To-Do", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = { showTools = !showTools }) {
                Text(if (showTools) "닫기" else if (toolsActive) "🔍 적용 중" else "🔍")
            }
        }
        AnimatedVisibility(visible = showTools) {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it.replace("\n", "") },
                    placeholder = { Text("검색 (제목·메모)") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                )
                ChipRow {
                    AppChip("모든 태그", catFilter == null) { catFilter = null }
                    data.cats.forEach { c -> AppChip(c.name, catFilter == c.id, dotColor = c.color) { catFilter = c.id } }
                }
                ChipRow {
                    listOf("" to "등록순", "NAME" to "이름순", "PRIO" to "우선순위순").forEach { (v, l) ->
                        AppChip(l, sort == v) { sort = v }
                    }
                }
            }
        }
        ChipRow {
            listOf("우선순위", "태그", "날짜").forEachIndexed { i, l ->
                AppChip(l, sub == i) { sub = i; completed = false }
            }
        }
        if (sub < 2) {
            ChipRow {
                AppChip("할 일", !completed) { completed = false }
                AppChip("완료한 일", completed) { completed = true }
            }
        }
        if (sub == 2) {
            ChipRow {
                listOf("MONTH" to "월", "WEEK" to "주", "DAY" to "일", "NONE" to "무기한").forEach { (v, l) ->
                    AppChip(l, unit == v) { unit = v; ref = today }
                }
            }
            if (unit != "NONE") {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = { ref = step(unit, ref, -1) }) { Text("‹", fontSize = 22.sp) }
                    Text(periodLabel(unit, ref), fontWeight = FontWeight.Bold)
                    TextButton(onClick = { ref = step(unit, ref, 1) }) { Text("›", fontSize = 22.sp) }
                }
            }
        }

        // 탭/구분/기간이 바뀌면 스크롤과 "더보기" 상태가 처음으로 돌아갑니다.
        key(sub, completed, unit, ref) {
            val limits = remember { mutableStateMapOf<String, Int>() }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                when (sub) {
                    0 -> (1..4).forEach { p ->
                        val l = view(data.tasks.filter { it.priority == p && data.isDone(it, today) == completed }, today)
                        Group("$p. ${QUADRANTS[p - 1]}", "p$p", l, true, limits, null, data, today, canDrag, onOpen, onToggle, onReorder)
                    }
                    1 -> data.cats.forEach { c ->
                        val l = view(data.tasks.filter { it.categoryId == c.id && data.isDone(it, today) == completed }, today)
                        Group(c.name, "c${c.id}", l, true, limits, null, data, today, canDrag, onOpen, onToggle, onReorder)
                    }
                    else -> {
                        val first = ref.withDayOfMonth(1)
                        val last = ref.withDayOfMonth(ref.lengthOfMonth())
                        val mon = monday(ref)
                        when (unit) {
                            "MONTH" -> Group(
                                "월 단위", "m",
                                view(data.tasks.filter { it.unit == "MONTH" && it.occursInRange(first, last) }, ref),
                                false, limits, ref, data, today, canDrag, onOpen, onToggle, onReorder
                            )
                            "WEEK" -> Group(
                                "주 단위", "w",
                                view(data.tasks.filter { it.unit == "WEEK" && it.occursInRange(mon, mon.plusDays(6)) }, ref),
                                false, limits, ref, data, today, canDrag, onOpen, onToggle, onReorder
                            )
                            "NONE" -> Group(
                                "무기한", "n",
                                view(data.tasks.filter { it.unit == "NONE" }, today),
                                false, limits, null, data, today, canDrag, onOpen, onToggle, onReorder
                            )
                            else -> {
                                listOf("DAY" to "오늘의 일", "WEEK" to "이번 주 할 일", "MONTH" to "이번 달 할 일").forEach { (u, title) ->
                                    Group(
                                        title, "d$u",
                                        view(data.tasks.filter { it.unit == u && it.occursOn(ref) }, ref),
                                        false, limits, ref, data, today, canDrag, onOpen, onToggle, onReorder
                                    )
                                }
                            }
                        }
                    }
                }
                val empty = if (sub < 2) data.tasks.none { data.isDone(it, today) == completed } else false
                if (empty) EmptyText(if (completed) "완료한 일이 없어요" else "할 일이 없어요")
            }
        }
    }
}

private fun step(unit: String, ref: LocalDate, n: Int): LocalDate = when (unit) {
    "MONTH" -> ref.withDayOfMonth(1).plusMonths(n.toLong())
    "WEEK" -> ref.plusWeeks(n.toLong())
    else -> ref.plusDays(n.toLong())
}

private fun periodLabel(unit: String, ref: LocalDate): String = when (unit) {
    "MONTH" -> "${ref.year}년 ${ref.monthValue}월"
    "WEEK" -> {
        val m = monday(ref)
        "${m.monthValue}/${m.dayOfMonth} ~ ${m.plusDays(6).monthValue}/${m.plusDays(6).dayOfMonth}"
    }
    else -> "${ref.monthValue}월 ${ref.dayOfMonth}일 (${WEEKDAY_NAMES[ref.dayOfWeek.value - 1]})"
}

@Composable
private fun Group(
    title: String,
    key: String,
    list: List<Task>,
    limited: Boolean,
    limits: MutableMap<String, Int>,
    date: LocalDate?,
    data: Data,
    today: LocalDate,
    canDrag: Boolean,
    onOpen: (Task, LocalDate?) -> Unit,
    onToggle: (Task, LocalDate) -> Unit,
    onReorder: (List<Task>) -> Unit
) {
    if (list.isEmpty()) return
    val lim = if (limited) (limits[key] ?: 6) else Int.MAX_VALUE
    Text(
        "$title  ${list.size}",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier.padding(top = 14.dp, bottom = 2.dp)
    )
    ReorderColumn(items = list.take(lim), enabled = canDrag, onReorder = onReorder) { t ->
        TaskRow(
            t, data, date, today,
            onToggle = { onToggle(t, date ?: today) },
            onClick = { onOpen(t, date) }
        )
    }
    if (list.size > lim) {
        OutlinedButton(
            onClick = { limits[key] = lim + 10 },
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            shape = RoundedCornerShape(12.dp)
        ) { Text("더보기 · ${minOf(10, list.size - lim)}개 더 (남은 ${list.size - lim}개)") }
    }
}
