package com.example.todo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.todo.R
import com.example.todo.data.Settings
import com.example.todo.data.SubTask
import com.example.todo.data.Task
import com.example.todo.domain.Data
import com.example.todo.domain.QUADRANTS
import com.example.todo.domain.QUADRANT_HINTS
import com.example.todo.domain.WEEKDAY_NAMES
import com.example.todo.domain.longDate
import com.example.todo.domain.weekStart
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.delay

private data class SubDraft(val id: Long, val text: String, val done: Boolean)

private enum class Page { MAIN, REPEAT, ALARM }

private val LEADS = listOf(0 to "정시", 5 to "5분 전", 10 to "10분 전", 30 to "30분 전", 60 to "1시간 전")
private val LEADS_MORE = LEADS + listOf(180 to "3시간 전", 1440 to "하루 전")

private fun leadLabel(m: Int): String = LEADS_MORE.firstOrNull { it.first == m }?.second ?: "${m}분 전"

private fun timeLabel(t: String): String {
    val v = runCatching { LocalTime.parse(t) }.getOrNull() ?: return t
    val h = if (v.hour % 12 == 0) 12 else v.hour % 12
    return (if (v.hour < 12) "오전 " else "오후 ") + "%d:%02d".format(h, v.minute)
}

/** 매일 / 매주 월·수 / 매월 1·15일 */
private fun repeatLabel(unit: String, weekdays: Int, monthDays: Int): String = when {
    unit == "MONTH" -> {
        val days = (1..31).filter { ((monthDays shr (it - 1)) and 1) == 1 }
        if (days.isEmpty()) "매일" else "매월 " + days.joinToString("·") + "일"
    }
    weekdays == 0 -> "매일"
    else -> "매주 " + WEEKDAY_NAMES.filterIndexed { i, _ -> ((weekdays shr i) and 1) == 1 }.joinToString("·") + "요일"
}

/** 할 일 쓰기 · 수정. 한 줄에 하나씩, 누르면 그 자리에서 펼쳐지거나 작은 화면으로 들어갑니다. */
@Composable
fun EditSheet(
    existing: Task?,
    defaultPriority: Int,
    defaultDate: LocalDate?,
    data: Data,
    today: LocalDate,
    settings: Settings,
    onSave: (Task, Task?, List<String>, List<SubTask>) -> Unit,
    onDelete: (Long) -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit
) {
    val ctx = LocalContext.current
    val ex = existing
    var title by remember { mutableStateOf(ex?.title ?: "") }
    var priority by remember { mutableIntStateOf(ex?.priority ?: defaultPriority) }
    var catId by remember { mutableLongStateOf(ex?.categoryId ?: data.cats.firstOrNull()?.id ?: 1L) }
    var unit by remember { mutableStateOf(ex?.unit ?: "DAY") }
    var repeat by remember { mutableStateOf(ex != null && ex.mode == "REPEAT" && ex.unit != "NONE") }
    var weekdays by remember { mutableIntStateOf(if (ex != null && ex.unit != "MONTH") ex.weekdays else 0) }
    var monthDays by remember {
        mutableIntStateOf(
            if (ex != null && ex.unit == "MONTH") {
                if (ex.weekdays != 0) ex.weekdays else if (ex.dayOfMonth > 0) (1 shl (ex.dayOfMonth - 1)) else 0
            } else 0
        )
    }
    // 날짜 지정과 반복 모두 "기간"(시작일~종료일)을 가집니다. 기존 반복 할 일은 등록일을 시작일로 봅니다.
    var start by remember {
        mutableStateOf(
            ex?.startDate
                ?: ex?.let {
                    java.time.Instant.ofEpochMilli(it.createdAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()
                }
                ?: (defaultDate ?: today).toString()
        )
    }
    var end by remember { mutableStateOf(ex?.endDate ?: "") }
    var time by remember { mutableStateOf(ex?.time ?: "") }
    var alarm by remember { mutableIntStateOf(ex?.alarm ?: -1) }
    // 하위 작업은 늘 맨 아래에 빈 줄이 하나 있어서, 쓰면 바로 다음 줄이 생깁니다.
    val subs = remember {
        mutableStateListOf<SubDraft>().also { l ->
            if (ex != null) data.subsOf(ex).forEach { l.add(SubDraft(it.id, it.text, it.done)) }
            l.add(SubDraft(0L, "", false))
        }
    }
    val memos = remember {
        mutableStateListOf<String>().also { l ->
            if (ex != null) data.memosOf(ex).forEach { l.add(it.text) }
            if (l.isEmpty()) l.add("")
        }
    }
    // 무기한이나 반복을 껐을 때 돌아갈 단위 (기존 할 일의 월/주/일 표시는 그대로 지킵니다)
    val dateUnit = remember { ex?.takeIf { it.mode == "DATE" && it.unit != "NONE" }?.unit ?: "DAY" }

    var page by remember { mutableStateOf(Page.MAIN) }
    var opened by remember { mutableStateOf("") }   // 펼쳐 둔 줄: start, end, cat, prio
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    val mainScroll = rememberScrollState()

    fun cleanSubs() = subs.filter { it.text.isNotBlank() }
    fun cleanMemos() = memos.filter { it.isNotBlank() }

    // 쓰던 내용이 있으면 닫기 전에 한 번 물어봅니다.
    val now = listOf(title, priority, catId, unit, repeat, weekdays, monthDays, start, end, time, alarm, cleanSubs(), cleanMemos())
    val before = remember { now }
    val leave: () -> Unit = { if (now != before) confirmLeave = true else onCancel() }
    BackHandler { if (page != Page.MAIN) page = Page.MAIN else leave() }

    val titleFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (ex == null) {
            delay(350)
            titleFocus.requestFocus()
        }
    }

    val endless = unit == "NONE"
    val toggle: (String) -> Unit = { k -> opened = if (opened == k) "" else k }
    val pickStart: (LocalDate) -> Unit = { d ->
        start = d.toString()
        if (end.isNotBlank() && end < start) end = ""
        opened = ""
    }
    val pickEnd: (LocalDate) -> Unit = { d ->
        end = if (!repeat && d.toString() == start) "" else maxOf(d.toString(), start)
        opened = ""
    }

    val save: () -> Unit = {
        val rep = repeat && !endless
        val s = if (!endless) start else null
        val e0 = if (s != null) end.takeIf { it.isNotBlank() } else null
        val e = if (e0 != null && s != null && e0 < s) s else e0
        val base = ex ?: Task(title = "")
        val task = base.copy(
            title = title.trim(),
            priority = priority,
            categoryId = catId,
            unit = unit,
            mode = if (rep) "REPEAT" else "DATE",
            weekdays = if (rep && unit == "MONTH") monthDays else if (rep) weekdays else 0,
            dayOfMonth = 0,
            startDate = s,
            endDate = e,
            time = time.ifBlank { null },
            alarm = alarm
        )
        onSave(task, ex, cleanMemos(), cleanSubs().map { SubTask(id = it.id, taskId = 0L, text = it.text, done = it.done) })
        onDone()
    }

    when (page) {
        Page.REPEAT -> RepeatPage(
            repeat, unit, weekdays, monthDays, start, end, today,
            onBack = { page = Page.MAIN },
            onOff = { if (repeat) { repeat = false; unit = dateUnit; end = "" } },
            onKind = { u ->
                val first = LocalDate.parse(start)
                // 날짜 지정에서 쓰던 종료일이 반복 종료일로 남지 않게 비웁니다.
                if (!repeat) end = ""
                repeat = true
                unit = u
                // 처음 고를 때는 시작일의 요일 · 날짜를 미리 골라 둡니다.
                if (u == "DAY") weekdays = 0
                if (u == "WEEK" && weekdays == 0) weekdays = 1 shl (first.dayOfWeek.value - 1)
                if (u == "MONTH" && monthDays == 0) monthDays = 1 shl (first.dayOfMonth - 1)
            },
            onWeekday = { i -> weekdays = weekdays xor (1 shl i) },
            onMonthDay = { d -> monthDays = monthDays xor (1 shl (d - 1)) },
            onEnd = { end = it }
        )

        Page.ALARM -> AlarmPage(alarm, settings, { alarm = it }) { page = Page.MAIN }

        Page.MAIN -> Column(Modifier.fillMaxWidth()) {
            PageHeader(if (ex == null) "새 할 일" else "할 일 수정", leave) {
                if (ex != null) TextButton(onClick = { confirmDelete = true }) { Text("삭제", color = RED) }
            }
            PageScroll(mainScroll, Modifier.weight(1f)) {
                RowCard {
                    Box(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                        PlainField(
                            title, { title = it.replace("\n", "") }, "제목",
                            Modifier.focusRequester(titleFocus), size = 22.sp, family = Jua
                        )
                    }
                    Line()
                    SwitchLine(R.drawable.ic_row_endless, "무기한", endless) { on ->
                        opened = ""
                        if (on) {
                            repeat = false
                            unit = "NONE"
                        } else unit = dateUnit
                    }
                    Line()
                    SwitchLine(R.drawable.ic_row_clock, "하루 종일", time.isBlank()) { on ->
                        time = if (on) "" else ex?.time ?: "09:00"
                    }
                    if (!endless) {
                        val s = LocalDate.parse(start)
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            BigPick(longDate(s), opened == "start", Modifier.weight(1f)) { toggle("start") }
                            Text("→", fontSize = 20.sp, color = MaterialTheme.colorScheme.outline)
                            BigPick(
                                when {
                                    end.isNotBlank() -> longDate(LocalDate.parse(end))
                                    repeat -> "계속"
                                    else -> longDate(s)
                                },
                                opened == "end", Modifier.weight(1f)
                            ) { toggle("end") }
                        }
                        if (opened == "start") MiniCalendar(s, s, null, today, pickStart)
                        if (opened == "end") {
                            MiniCalendar(if (end.isBlank()) s else LocalDate.parse(end), if (end.isBlank() && repeat) null else if (end.isBlank()) s else LocalDate.parse(end), s, today, pickEnd)
                        }
                    }
                    if (time.isNotBlank()) {
                        BigPick(timeLabel(time), false, Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                            pickTime(ctx, time) { time = it }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                RowCard {
                    val cat = data.cat(catId)
                    ValueLine(R.drawable.ic_nav_tag, "카테고리", cat?.name ?: "", tomato = cat?.let { tomatoFor(it.color) }) { toggle("cat") }
                    if (opened == "cat") data.cats.forEach { c ->
                        ChoiceLine(c.name, catId == c.id, tomatoFor(c.color)) { catId = c.id; opened = "" }
                    }
                    Line()
                    ValueLine(
                        R.drawable.ic_row_flag, "우선순위",
                        if (priority in 1..4) QUADRANTS[priority - 1] else "없음",
                        tomato = if (priority in 1..4) tomatoOf(priority) else null
                    ) { toggle("prio") }
                    if (opened == "prio") {
                        ChoiceLine("없음", priority == 0, tomatoOf(0)) { priority = 0; opened = "" }
                        (1..4).forEach { p ->
                            ChoiceLine(QUADRANTS[p - 1], priority == p, tomatoOf(p), QUADRANT_HINTS[p - 1]) { priority = p; opened = "" }
                        }
                    }
                    if (!endless) {
                        Line()
                        ValueLine(R.drawable.ic_row_repeat, "반복", if (repeat) repeatLabel(unit, weekdays, monthDays) else "안 함") {
                            opened = ""
                            page = Page.REPEAT
                        }
                    }
                    Line()
                    val target = if (priority == 0) settings.minPriority >= 4 else priority <= settings.minPriority
                    ValueLine(
                        R.drawable.ic_row_bell, "알림",
                        when {
                            !settings.notifOn -> "앱 알림 꺼짐"
                            alarm == -2 -> "없음"
                            endless -> "무기한은 알림 없음"
                            time.isBlank() && alarm != -2 -> "시간을 정하면 알려줘요"
                            alarm >= 0 -> leadLabel(alarm)
                            !target -> "기본 · 받지 않음"
                            else -> "기본 · " + leadLabel(settings.lead)
                        }
                    ) {
                        opened = ""
                        page = Page.ALARM
                    }
                }

                RowCard {
                    Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
                        LineIcon(R.drawable.ic_row_list, Modifier.padding(top = 12.dp))
                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                            subs.forEachIndexed { i, s ->
                                Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (s.text.isNotBlank() && !(repeat && !endless)) {
                                        TomatoCheck(s.done, tomatoOf(priority)) { subs[i] = subs[i].copy(done = !s.done) }
                                    } else Spacer(Modifier.width(8.dp))
                                    PlainField(
                                        s.text,
                                        { v ->
                                            subs[i] = subs[i].copy(text = v.replace("\n", ""))
                                            if (i == subs.lastIndex && v.isNotBlank()) subs.add(SubDraft(0L, "", false))
                                        },
                                        if (i == 0) "하위 작업" else "하위 작업 추가",
                                        Modifier.weight(1f)
                                    )
                                    if (i != subs.lastIndex) RemoveButton { subs.removeAt(i) }
                                }
                            }
                        }
                    }
                    Line()
                    Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
                        LineIcon(R.drawable.ic_nav_memo, Modifier.padding(top = 12.dp))
                        Column(Modifier.weight(1f).padding(start = 16.dp)) {
                            memos.forEachIndexed { i, m ->
                                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(verticalAlignment = Alignment.Top) {
                                    PlainField(
                                        m, { memos[i] = it }, "노트",
                                        Modifier.weight(1f).padding(vertical = 13.dp), singleLine = false
                                    )
                                    if (memos.size > 1 || m.isNotBlank()) RemoveButton {
                                        memos.removeAt(i)
                                        if (memos.isEmpty()) memos.add("")
                                    }
                                }
                            }
                            if (memos.last().isNotBlank()) {
                                TextButton(onClick = { memos.add("") }) { Text("+ 노트 하나 더") }
                            }
                        }
                    }
                }
            }
            SaveBar(title.isNotBlank(), leave, save)
        }
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("저장하지 않고 닫을까요?") },
            text = { Text("지금까지 쓴 내용이 사라져요.") },
            dismissButton = { CancelButton("계속 쓰기") { confirmLeave = false } },
            confirmButton = { AppButton(onClick = { confirmLeave = false; onCancel() }) { Text("닫기") } }
        )
    }
    if (confirmDelete && ex != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("삭제할까요?") },
            text = { Text("'${ex.title}' 과(와) 하위 작업, 노트, 완료 기록이 모두 지워져요.") },
            dismissButton = { CancelButton(onClick = { confirmDelete = false }) },
            confirmButton = { AppButton(onClick = { confirmDelete = false; onDelete(ex.id) }) { Text("삭제") } }
        )
    }
}

/** 반복: 안 함 / 매일 / 매주(요일) / 매월(날짜) + 기간 */
@Composable
private fun RepeatPage(
    repeat: Boolean,
    unit: String,
    weekdays: Int,
    monthDays: Int,
    start: String,
    end: String,
    today: LocalDate,
    onBack: () -> Unit,
    onOff: () -> Unit,
    onKind: (String) -> Unit,
    onWeekday: (Int) -> Unit,
    onMonthDay: (Int) -> Unit,
    onEnd: (String) -> Unit
) {
    val monthly = repeat && unit == "MONTH"
    val weekly = repeat && !monthly && (unit == "WEEK" || weekdays != 0)
    val daily = repeat && !monthly && !weekly
    var picking by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        PageHeader("반복", onBack)
        PageScroll(rememberScrollState(), Modifier.weight(1f)) {
            Text(
                if (repeat) "이 할 일은 ${repeatLabel(unit, weekdays, monthDays)} 반복돼요." else "이 할 일은 반복하지 않아요.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(start = 8.dp)
            )
            RowCard {
                ChoiceLine("반복 안 함", !repeat, onClick = onOff)
                Line()
                ChoiceLine("매일", daily) { onKind("DAY") }
                Line()
                ChoiceLine("매주", weekly) { if (!weekly) onKind("WEEK") }
                if (weekly) {
                    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 10.dp)) {
                        // 일요일부터
                        listOf(6, 0, 1, 2, 3, 4, 5).forEach { i ->
                            val on = ((weekdays shr i) and 1) == 1
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(CircleShape)
                                    .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                                    .selectable(selected = on, role = Role.Checkbox) { onWeekday(i) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    WEEKDAY_NAMES[i],
                                    fontSize = 15.sp,
                                    color = if (on) MaterialTheme.colorScheme.onPrimary else if (i == 6) RED else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                Line()
                ChoiceLine("매월", monthly) { if (!monthly) onKind("MONTH") }
                if (monthly) {
                    Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) { DayGrid(monthDays, onMonthDay) }
                }
            }
            if (repeat) {
                SectionLabel("기간")
                RowCard {
                    ChoiceLine("계속 반복", end.isBlank() && !picking) { picking = false; onEnd("") }
                    Line()
                    ChoiceLine(
                        if (end.isBlank()) "종료 날짜" else "종료 날짜 · " + longDate(LocalDate.parse(end)),
                        end.isNotBlank() || picking
                    ) { picking = !picking }
                    if (picking) {
                        val s = LocalDate.parse(start)
                        val e = if (end.isBlank()) null else LocalDate.parse(end)
                        MiniCalendar(e ?: s, e, s, today) { onEnd(it.toString()); picking = false }
                    }
                }
            }
        }
    }
}

/** 이 할 일의 알림. "기본"은 설정 → 알림에서 정한 값을 따릅니다. */
@Composable
private fun AlarmPage(alarm: Int, settings: Settings, onPick: (Int) -> Unit, onBack: () -> Unit) {
    val target = settings.minPriority
    Column(Modifier.fillMaxWidth()) {
        PageHeader("알림", onBack)
        PageScroll(rememberScrollState(), Modifier.weight(1f)) {
            Text(
                if (settings.notifOn) "이 할 일에만 적용돼요. 시간이 정해진 할 일에 알림이 와요."
                else "지금은 설정에서 앱 알림이 꺼져 있어서, 골라 둬도 알림이 오지 않아요.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(start = 8.dp)
            )
            RowCard {
                ChoiceLine(
                    "기본",
                    alarm == -1,
                    sub = "설정을 따라요 · " + leadLabel(settings.lead) +
                        (if (target >= 4) "" else if (target == 2) " (지금 따기 · 얼른 솎기만)" else " (지금 따기만)")
                ) { onPick(-1) }
                Line()
                ChoiceLine("알림 없음", alarm == -2) { onPick(-2) }
            }
            SectionLabel("직접 정하기")
            RowCard {
                LEADS_MORE.forEachIndexed { i, (v, l) ->
                    if (i > 0) Line()
                    ChoiceLine(l, alarm == v) { onPick(v) }
                }
            }
        }
    }
}

// ---------- 화면을 이루는 조각들

@Composable
fun PageHeader(title: String, onBack: () -> Unit, action: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onBack) { Text("‹ 뒤로") }
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        action()
    }
}

@Composable
fun PageScroll(state: ScrollState, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().verticalScroll(state).padding(horizontal = 14.dp).padding(bottom = 16.dp), content = content)
}

@Composable
fun RowCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest),
        content = content
    )
}

@Composable
fun Line() {
    HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
fun LineIcon(id: Int, modifier: Modifier = Modifier) {
    Icon(painterResource(id), contentDescription = null, modifier = modifier.size(24.dp), tint = MaterialTheme.colorScheme.outline)
}

@Composable
private fun SwitchLine(icon: Int, label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        LineIcon(icon)
        Text(label, fontSize = 15.sp, maxLines = 1, modifier = Modifier.weight(1f).padding(start = 14.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun ValueLine(icon: Int, label: String, value: String, tomato: Int? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 58.dp).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LineIcon(icon)
        Text(label, fontSize = 15.sp, maxLines = 1, modifier = Modifier.padding(start = 14.dp, end = 12.dp))
        Spacer(Modifier.weight(1f))
        if (tomato != null) {
            Tomato(tomato, size = 20.dp)
            Spacer(Modifier.width(6.dp))
        }
        Text(
            value,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            color = MaterialTheme.colorScheme.outline
        )
    }
}

/** 하나만 고르는 줄. 고르면 빈 토마토가 채워집니다. */
@Composable
fun ChoiceLine(label: String, selected: Boolean, tomato: Int = 0, sub: String? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 54.dp)
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Tomato(tomato, size = 26.dp, filled = selected)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(label, fontSize = 15.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
            if (sub != null) Text(sub, fontSize = 13.sp, color = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
private fun BigPick(text: String, open: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (open) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun RemoveButton(onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text("✕", color = MaterialTheme.colorScheme.outline) }
}

/** 테두리 없는 글칸 */
@Composable
fun PlainField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 16.sp,
    family: FontFamily = Dodum,
    singleLine: Boolean = true,
    minHeight: Dp = 0.dp
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        textStyle = TextStyle(fontFamily = family, fontSize = size, color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { inner ->
            Box(Modifier.heightIn(min = minHeight)) {
                if (value.isEmpty()) Text(hint, fontSize = size, fontFamily = family, color = MaterialTheme.colorScheme.outline)
                inner()
            }
        }
    )
}

/** 줄 아래로 펼쳐지는 작은 달력 */
@Composable
private fun MiniCalendar(show: LocalDate, selected: LocalDate?, min: LocalDate?, today: LocalDate, onPick: (LocalDate) -> Unit) {
    var month by remember { mutableStateOf(show.withDayOfMonth(1)) }
    val first = weekStart(month)
    val weeks = ((month.dayOfWeek.value % 7) + month.lengthOfMonth() + 6) / 7
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { month = month.minusMonths(1) }) { Text("‹", fontSize = 20.sp) }
            Text(
                "${month.year}년 ${month.monthValue}월",
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { month = month.plusMonths(1) }) { Text("›", fontSize = 20.sp) }
        }
        Row(Modifier.fillMaxWidth()) {
            listOf(6, 0, 1, 2, 3, 4, 5).forEach { i ->
                Text(
                    WEEKDAY_NAMES[i],
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    color = if (i == 6) RED else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        for (w in 0 until weeks) Row(Modifier.fillMaxWidth()) {
            for (i in 0..6) {
                val d = first.plusDays((w * 7 + i).toLong())
                val usable = d.month == month.month && (min == null || !d.isBefore(min))
                val on = d == selected && d.month == month.month
                Box(Modifier.weight(1f).height(42.dp), contentAlignment = Alignment.Center) {
                    if (d.month == month.month) Box(
                        Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .then(if (d == today && !on) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                            .clickable(enabled = usable) { onPick(d) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "${d.dayOfMonth}",
                            fontSize = 15.sp,
                            color = when {
                                on -> MaterialTheme.colorScheme.onPrimary
                                !usable -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                                i == 0 -> RED
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }
    }
}

/** 아래에 늘 떠 있는 취소 | 저장 */
@Composable
fun SaveBar(canSave: Boolean, onCancel: () -> Unit, onSave: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 14.dp), contentAlignment = Alignment.Center) {
        Surface(shape = RoundedCornerShape(30.dp), color = Color.White, shadowElevation = 4.dp) {
            Row(Modifier.height(56.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onCancel, modifier = Modifier.width(112.dp)) {
                    Text("취소", fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface)
                }
                Box(Modifier.width(1.dp).height(18.dp).background(MaterialTheme.colorScheme.outlineVariant))
                TextButton(onClick = onSave, enabled = canSave, modifier = Modifier.width(112.dp)) {
                    Text(
                        "저장",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (canSave) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                }
            }
        }
    }
}
