package com.example.todo.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.todo.data.Task
import com.example.todo.domain.Data
import com.example.todo.domain.DoneEntry
import com.example.todo.domain.isRepeat
import com.example.todo.domain.latestDate
import com.example.todo.domain.shortDate
import java.time.LocalDate

@Composable
fun TagScreen(
    data: Data,
    today: LocalDate,
    onOpen: (Task, LocalDate?) -> Unit,
    onToggle: (Task, LocalDate) -> Unit,
    onReorder: (List<Task>) -> Unit
) {
    var show by rememberSaveable { mutableStateOf("ALL") }         // ALL 전체 / OPEN 할 일 / DONE 완료한 일
    var query by rememberSaveable { mutableStateOf("") }
    var catFilter by rememberSaveable { mutableStateOf<Long?>(null) }
    var sort by rememberSaveable { mutableStateOf("") }           // ""(등록순), NAME, PRIO
    var showTools by rememberSaveable { mutableStateOf(false) }

    val toolsActive = query.isNotBlank() || sort != ""
    // 끌어서 순서 바꾸기는 "전체"와 "할 일"의 "등록순"일 때만
    val canDrag = sort == "" && show != "DONE"

    fun matches(t: Task): Boolean =
        query.isBlank() || t.title.contains(query, true) || data.memosOf(t).any { it.text.contains(query, true) }

    fun rank(t: Task): Int = if (t.priority == 0) 5 else t.priority

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).padding(top = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("태그", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = { showTools = !showTools }) {
                Text(if (showTools) "닫기" else if (toolsActive) "검색·정렬 적용 중" else "검색·정렬")
            }
        }
        AnimatedVisibility(visible = showTools) {
            Column {
                AppField(
                    value = query,
                    onValueChange = { query = it.replace("\n", "") },
                    placeholder = { Text("검색 (제목·메모)") },
                    singleLine = true,
                    trailingIcon = if (query.isEmpty()) null else {
                        { TextButton(onClick = { query = "" }) { Text("지우기") } }
                    },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                )
                ChipRow {
                    listOf("" to "등록순", "NAME" to "이름순", "PRIO" to "우선순위순").forEach { (v, l) ->
                        AppChip(l, sort == v) { sort = v }
                    }
                }
            }
        }
        // 태그 보기는 상단에 항상 보입니다.
        ChipRow(wrap = false) {
            AppChip("모든 태그", catFilter == null) { catFilter = null }
            data.cats.forEach { c -> AppChip(c.name, catFilter == c.id, dotColor = c.color) { catFilter = c.id } }
        }
        ChipRow {
            listOf("ALL" to "전체", "OPEN" to "할 일", "DONE" to "완료한 일").forEach { (v, l) ->
                AppChip(l, show == v) { show = v }
            }
        }

        // 구분/태그가 바뀌면 스크롤과 "더보기" 상태가 처음으로 돌아갑니다.
        key(show, catFilter) {
            val limits = remember { mutableStateMapOf<String, Int>() }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 88.dp)) {
                val cats = data.cats.filter { catFilter == null || it.id == catFilter }
                if (show != "DONE") {
                    // 반복 할 일은 가장 최근 날짜 하나만 보여줍니다. 전체에서는 완료한 일도 제자리에 함께 보입니다.
                    val all = show == "ALL"
                    val dates = HashMap<Long, LocalDate?>()
                    val open = ArrayList<Task>()
                    for (t in data.tasks) {
                        if (!matches(t)) continue
                        if (t.isRepeat()) {
                            val d = t.latestDate(today) ?: continue
                            if (!all && data.isDone(t, d)) continue
                            dates[t.id] = d
                            open.add(t)
                        } else if (all || !data.isDone(t, today)) {
                            open.add(t)
                        }
                    }
                    if (open.none { t -> cats.any { it.id == t.categoryId } }) EmptyText()
                    cats.forEach { c ->
                        var l = open.filter { it.categoryId == c.id }
                        l = when (sort) {
                            "NAME" -> l.sortedBy { it.title }
                            "PRIO" -> l.sortedBy { rank(it) }
                            else -> l
                        }
                        OpenGroup(c.name, c.color, "c${c.id}", l, dates, limits, data, today, canDrag, onOpen, onToggle, onReorder)
                    }
                } else {
                    // 완료한 일: 반복 할 일은 날짜마다 전부, 최신 날짜 순서
                    val entries = data.doneEntries().filter { matches(it.task) }
                    if (entries.none { e -> cats.any { it.id == e.task.categoryId } }) EmptyText("완료한 일이 없어요")
                    cats.forEach { c ->
                        var l = entries.filter { it.task.categoryId == c.id }
                        l = when (sort) {
                            "NAME" -> l.sortedBy { it.task.title }
                            "PRIO" -> l.sortedBy { rank(it.task) }
                            else -> l
                        }
                        DoneGroup(c.name, c.color, "c${c.id}", l, limits, data, today, onOpen, onToggle)
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        content = content
    )
}

@Composable
private fun GroupHeader(title: String, color: Long, count: Int) {
    Row(Modifier.padding(start = 8.dp, top = 6.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Tomato(tomatoFor(color), size = 22.dp)
        Spacer(Modifier.width(6.dp))
        Text(
            "$title  $count",
            style = MaterialTheme.typography.titleMedium
        )
    }
}

@Composable
private fun MoreButton(lim: Int, total: Int, onClick: () -> Unit) {
    AppOutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
    ) { Text("더보기 · ${minOf(10, total - lim)}개 더 (남은 ${total - lim}개)") }
}

@Composable
private fun OpenGroup(
    title: String,
    color: Long,
    key: String,
    list: List<Task>,
    dates: Map<Long, LocalDate?>,
    limits: MutableMap<String, Int>,
    data: Data,
    today: LocalDate,
    canDrag: Boolean,
    onOpen: (Task, LocalDate?) -> Unit,
    onToggle: (Task, LocalDate) -> Unit,
    onReorder: (List<Task>) -> Unit
) {
    val lim = limits[key] ?: 6
    if (list.isEmpty()) return
    GroupCard {
        GroupHeader(title, color, list.size)
        ReorderColumn(items = list.take(lim), enabled = canDrag, onReorder = onReorder) { t ->
            val d = dates[t.id]
            TaskRow(
                t, data, d, today,
                onToggle = { onToggle(t, d ?: today) },
                onClick = { onOpen(t, d) },
                extra = d?.let { shortDate(it) }
            )
        }
        if (list.size > lim) MoreButton(lim, list.size) { limits[key] = lim + 10 }
    }
}

@Composable
private fun DoneGroup(
    title: String,
    color: Long,
    key: String,
    list: List<DoneEntry>,
    limits: MutableMap<String, Int>,
    data: Data,
    today: LocalDate,
    onOpen: (Task, LocalDate?) -> Unit,
    onToggle: (Task, LocalDate) -> Unit
) {
    val lim = limits[key] ?: 6
    if (list.isEmpty()) return
    GroupCard {
        GroupHeader(title, color, list.size)
        list.take(lim).forEach { e ->
            Column(Modifier.fillMaxWidth().heightIn(min = 60.dp)) {
                TaskRow(
                    e.task, data, e.date, today,
                    onToggle = { onToggle(e.task, e.date ?: today) },
                    onClick = { onOpen(e.task, e.date) },
                    extra = shortDate(e.date ?: e.sortDate),
                    // 반복 할 일은 날짜마다 한 줄씩이라 하위 작업은 개수만 보여줍니다.
                    showSubs = e.date == null
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
        if (list.size > lim) MoreButton(lim, list.size) { limits[key] = lim + 10 }
    }
}
