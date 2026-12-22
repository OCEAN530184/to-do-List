package com.example.todo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.todo.R
import com.example.todo.data.Settings
import com.example.todo.data.SubTask
import com.example.todo.data.Task
import com.example.todo.domain.Data
import com.example.todo.domain.IMPORTANCE
import com.example.todo.domain.WEEKDAY_NAMES
import com.example.todo.domain.isRepeat
import com.example.todo.domain.longDate
import kotlinx.coroutines.delay
import java.time.LocalDate

/** 새 할 일을 열 때 미리 채울 값 */
data class TaskDefaults(val title: String = "", val date: LocalDate? = null, val categoryId: Long = 0L, val importance: Int = 0)

private data class SubDraft(val id: Long, val text: String, val done: Boolean)

private enum class TaskSub { MAIN, REPEAT, ALARM }

private val LEADS = listOf(0 to "정시", 5 to "5분 전", 10 to "10분 전", 30 to "30분 전", 60 to "1시간 전", 180 to "3시간 전", 1440 to "하루 전")

fun leadLabel(m: Int): String = LEADS.firstOrNull { it.first == m }?.second ?: "${m}분 전"

/** 매일 / 매주 월·수 / 매월 1·15일 */
fun repeatLabel(unit: String, weekdays: Int, monthDays: Int): String = when {
    unit == "MONTH" -> {
        val days = (1..31).filter { ((monthDays shr (it - 1)) and 1) == 1 }
        if (days.isEmpty()) "매일" else "매월 " + days.joinToString("·") + "일"
    }
    unit == "WEEK" && weekdays != 0 -> "매주 " + WEEKDAY_NAMES.filterIndexed { i, _ -> ((weekdays shr i) and 1) == 1 }.joinToString("·") + "요일"
    weekdays == 0 -> "매일"
    else -> "매주 " + WEEKDAY_NAMES.filterIndexed { i, _ -> ((weekdays shr i) and 1) == 1 }.joinToString("·") + "요일"
}

/**
 * 할 일 열어보기 · 새로 쓰기.
 * 이미 있는 할 일은 고치면 나갈 때 바로 저장되고, 새 할 일은 아래 "저장"을 눌러야 저장됩니다.
 */
@Composable
fun TaskPage(
    existing: Task?,
    date: LocalDate,
    defaults: TaskDefaults,
    data: Data,
    today: LocalDate,
    settings: Settings,
    vm: TodoViewModel,
    onToggle: (Task, LocalDate) -> Unit,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val ex = existing
    var title by remember { mutableStateOf(ex?.title ?: defaults.title) }
    var importance by remember { mutableIntStateOf((ex?.priority ?: defaults.importance).coerceIn(0, 2)) }
    var catId by remember { mutableLongStateOf(ex?.categoryId ?: defaults.categoryId) }
    // 날짜 없음(언젠가)이면 unit = NONE
    var unit by remember { mutableStateOf(ex?.unit ?: if (defaults.date == null) "NONE" else "DAY") }
    var repeat by remember { mutableStateOf(ex != null && ex.isRepeat()) }
    var weekdays by remember { mutableIntStateOf(if (ex != null && ex.unit != "MONTH") ex.weekdays else 0) }
    var monthDays by remember {
        mutableIntStateOf(
            if (ex != null && ex.unit == "MONTH") {
                if (ex.weekdays != 0) ex.weekdays else if (ex.dayOfMonth > 0) (1 shl (ex.dayOfMonth - 1)) else 0
            } else 0
        )
    }
    var start by remember { mutableStateOf(ex?.startDate ?: (defaults.date ?: date).toString()) }
    var end by remember { mutableStateOf(ex?.endDate ?: "") }
    var time by remember { mutableStateOf(ex?.time ?: "") }
    var alarm by remember { mutableIntStateOf(ex?.alarm ?: -1) }
    val subs = remember {
        mutableStateListOf<SubDraft>().also { l -> if (ex != null) data.subsOf(ex).forEach { l.add(SubDraft(it.id, it.text, it.done)) } }
    }
    var newSub by remember { mutableStateOf("") }
    var note by remember { mutableStateOf(ex?.let { data.memosOf(it).joinToString("\n") { m -> m.text } } ?: "") }

    var page by remember { mutableStateOf(TaskSub.MAIN) }
    var sheet by remember { mutableStateOf("") }          // date / end / cat
    var newCat by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }

    val endless = unit == "NONE"
    val snapshot = listOf(title, importance, catId, unit, repeat, weekdays, monthDays, start, end, time, alarm, subs.toList(), newSub, note)
    val before = remember { snapshot }
    val changed = snapshot != before

    fun build(): Task {
        val rep = repeat && !endless
        val s = if (!endless) start else null
        val e0 = if (s != null) end.takeIf { it.isNotBlank() } else null
        val e = if (e0 != null && s != null && e0 < s) s else e0
        val base = ex ?: Task(title = "")
        return base.copy(
            title = title.trim(),
            priority = importance,
            categoryId = catId,
            unit = if (endless) "NONE" else if (rep) unit else (ex?.unit?.takeIf { it != "NONE" && ex.mode == "DATE" } ?: "DAY"),
            mode = if (rep) "REPEAT" else "DATE",
            weekdays = if (rep && unit == "MONTH") monthDays else if (rep) weekdays else 0,
            dayOfMonth = 0,
            startDate = s,
            endDate = e,
            time = if (endless) null else time.ifBlank { null },
            alarm = alarm
        )
    }

    fun subsToSave(): List<SubTask> {
        val all = subs.toList() + (if (newSub.isNotBlank()) listOf(SubDraft(0L, newSub.trim(), false)) else emptyList())
        // 이미 있는 하위 작업의 체크는 열어 둔 동안 바로 저장되니, 지금 값을 씁니다.
        val live = ex?.let { data.subsOf(it) }.orEmpty()
        return all.filter { it.text.isNotBlank() }.map { d ->
            SubTask(id = d.id, taskId = 0L, text = d.text.trim(), done = live.firstOrNull { it.id == d.id }?.done ?: d.done)
        }
    }

    fun commit(modify: (Task) -> Task = { it }) {
        if (title.isBlank()) return
        val t = modify(build())
        vm.saveTask(t, ex, listOf(note).filter { it.isNotBlank() }, subsToSave())
    }

    // 나가기: 있는 할 일은 바뀐 것만 저장, 새 할 일은 쓰던 게 있으면 물어봄
    val leave: () -> Unit = {
        when {
            ex != null -> {
                if (changed && title.isNotBlank()) commit()
                onClose()
            }
            changed && title.isNotBlank() -> confirmLeave = true
            else -> onClose()
        }
    }
    BackHandler(enabled = page == TaskSub.MAIN && sheet.isEmpty() && !newCat) { leave() }
    BackHandler(enabled = page != TaskSub.MAIN) { page = TaskSub.MAIN }

    val titleFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (ex == null && title.isEmpty()) {
            delay(300)
            titleFocus.requestFocus()
        }
    }

    when (page) {
        TaskSub.REPEAT -> RepeatPage(
            repeat, unit, weekdays, monthDays, start, end, today,
            onBack = { page = TaskSub.MAIN },
            onOff = { if (repeat) { repeat = false; unit = "DAY"; end = "" } },
            onKind = { u ->
                val first = LocalDate.parse(start)
                if (!repeat) end = ""
                repeat = true
                unit = u
                if (u == "DAY") weekdays = 0
                if (u == "WEEK" && weekdays == 0) weekdays = 1 shl (first.dayOfWeek.value - 1)
                if (u == "MONTH" && monthDays == 0) monthDays = 1 shl (first.dayOfMonth - 1)
            },
            onWeekday = { i -> weekdays = weekdays xor (1 shl i) },
            onMonthDay = { d -> monthDays = monthDays xor (1 shl (d - 1)) },
            onEnd = { end = it }
        )

        TaskSub.ALARM -> AlarmPage(alarm, settings, { alarm = it; page = TaskSub.MAIN }) { page = TaskSub.MAIN }

        TaskSub.MAIN -> FullPage {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 8.dp, end = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconBtn(R.drawable.ic_back, "뒤로", INK, leave)
                Text(if (ex == null) "새 할 일" else "", fontSize = 14.sp, color = MUTED, modifier = Modifier.weight(1f))
                if (ex != null) SmallTextButton("삭제", ACCENT) { confirmDelete = true }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 24.dp)) {
                // 제목: 체크칸 + 명조 큰 글씨
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (ex != null) {
                        val done = data.isDone(ex, date)
                        Box(Modifier.padding(end = 4.dp)) { CheckBox(done, if (done) "완료 취소" else "완료") { onToggle(ex, date) } }
                    }
                    PlainField(
                        title, { title = it.replace("\n", "") }, "할 일",
                        Modifier.focusRequester(titleFocus).padding(vertical = 8.dp),
                        size = 23.sp, family = Serif, bold = true, singleLine = false
                    )
                }
                InkRule()

                // 날짜
                val dateValue = when {
                    endless -> "언젠가 (날짜 없음)"
                    else -> {
                        val s = LocalDate.parse(start)
                        val head = if (s == today) "오늘" else if (s == today.plusDays(1)) "내일" else longDate(s)
                        val range = if (!repeat && end.isNotBlank() && end != start) " ~ " + longDate(LocalDate.parse(end)) else ""
                        head + range + (if (time.isNotBlank()) " " + timeLabel(time) else "")
                    }
                }
                ValueRow(R.drawable.ic_cal, "날짜", dateValue) { sheet = "date" }
                if (!endless) ValueRow(R.drawable.ic_repeat, "반복", if (repeat) repeatLabel(unit, weekdays, monthDays) else "안 함") { page = TaskSub.REPEAT }
                if (!endless) ValueRow(
                    R.drawable.ic_bell, "알림",
                    when {
                        !settings.notifOn -> "앱 알림 꺼짐"
                        alarm == -2 -> "없음"
                        time.isBlank() -> "시간을 정하면 울려요"
                        alarm >= 0 -> leadLabel(alarm)
                        else -> "기본 · " + leadLabel(settings.lead)
                    }
                ) { page = TaskSub.ALARM }
                ValueRow(R.drawable.ic_tag, "카테고리", data.cat(catId)?.name ?: "없음") { sheet = "cat" }

                // 중요도
                Row(Modifier.fillMaxWidth().heightIn(min = 50.dp), verticalAlignment = Alignment.CenterVertically) {
                    PIcon(R.drawable.ic_star)
                    Text("중요도", fontSize = 15.sp, modifier = Modifier.padding(start = 14.dp))
                }
                Row(Modifier.padding(start = 36.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IMPORTANCE.forEachIndexed { i, l -> Chip(l, importance == i, dots = if (importance == i) 0 else i) { importance = i } }
                }
                Dashed()

                // 하위 작업
                SectionTitle("하위 작업", top = 16.dp)
                subs.forEachIndexed { i, s ->
                    val live = ex?.let { t -> data.subsOf(t).firstOrNull { it.id == s.id } }
                    val checked = if (ex != null && live != null) data.subIsDone(ex, live, date) else s.done
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CheckBox(checked, s.text, 18.dp) {
                            if (ex != null && live != null) vm.toggleSub(ex, live, date) else subs[i] = s.copy(done = !s.done)
                        }
                        PlainField(
                            s.text, { v -> subs[i] = s.copy(text = v.replace("\n", "")) }, "하위 작업",
                            Modifier.weight(1f), size = 15.sp, color = if (checked) FAINT else INK, strike = checked
                        )
                        IconBtn(R.drawable.ic_close, "${s.text} 지우기", FAINT) { subs.removeAt(i) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { PIcon(R.drawable.ic_plus, size = 18.dp) }
                    PlainField(
                        newSub,
                        { v ->
                            if (v.contains("\n")) {
                                if (newSub.isNotBlank()) subs.add(SubDraft(0L, newSub.trim(), false))
                                newSub = ""
                            } else newSub = v
                        },
                        "항목 추가", Modifier.weight(1f), size = 15.sp, singleLine = false
                    )
                    if (newSub.isNotBlank()) SmallTextButton("추가", INK) {
                        subs.add(SubDraft(0L, newSub.trim(), false))
                        newSub = ""
                    }
                }

                // 노트
                SectionTitle("노트", top = 16.dp)
                PlainField(note, { note = it }, "메모를 적어 두세요", Modifier.padding(vertical = 6.dp), size = 15.sp, singleLine = false, color = MUTED)
            }

            // 아래 버튼
            Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (ex == null) {
                    BarButton("취소", Modifier.weight(1f), faint = true, onClick = leave)
                    BarButton("저장", Modifier.weight(1f), filled = true, enabled = title.isNotBlank()) {
                        commit()
                        onClose()
                    }
                } else {
                    val done = data.isDone(ex, date)
                    when {
                        endless -> BarButton("오늘로", Modifier.weight(1f)) {
                            commit { it.copy(unit = "DAY", mode = "DATE", startDate = today.toString(), endDate = null) }
                            onClose()
                        }
                        !repeat && !done -> BarButton("내일로", Modifier.weight(1f)) {
                            val next = maxOf(today, LocalDate.parse(start)).plusDays(1)
                            commit { it.copy(startDate = next.toString(), endDate = null) }
                            onClose()
                        }
                        else -> {}
                    }
                    BarButton(if (done) "완료 취소" else "완료", Modifier.weight(1f), filled = !done) {
                        if (changed) commit()
                        onToggle(ex, date)
                        onClose()
                    }
                }
            }
        }
    }

    // 날짜 고르기
    PaperSheet(visible = sheet == "date" || sheet == "end", onDismiss = { sheet = "" }) {
        if (sheet == "end") {
            SheetTitle("끝나는 날")
            OptionRow("하루만", selected = end.isBlank()) { end = ""; sheet = "date" }
            val s = LocalDate.parse(start)
            MonthCalendar(if (end.isBlank()) null else LocalDate.parse(end), today, null) { d ->
                end = if (d <= s) "" else d.toString()
                sheet = "date"
            }
        } else {
            SheetTitle("날짜")
            val cur = if (endless) null else LocalDate.parse(start)
            Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip("오늘", cur == today) { unit = if (endless) "DAY" else unit; start = today.toString(); if (end < start) end = "" }
                Chip("내일", cur == today.plusDays(1)) { unit = if (endless) "DAY" else unit; start = today.plusDays(1).toString(); if (end < start) end = "" }
                Chip("언젠가", endless) { unit = "NONE"; repeat = false; end = ""; time = "" }
            }
            MonthCalendar(cur, today, data) { d ->
                if (endless) unit = "DAY"
                start = d.toString()
                if (end.isNotBlank() && end <= start) end = ""
            }
            if (!endless) {
                Dashed()
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("시간", fontSize = 16.sp, modifier = Modifier.weight(1f))
                    if (time.isNotBlank()) SmallTextButton(timeLabel(time), INK) { pickTime(ctx, time) { time = it } }
                    Switch(
                        checked = time.isNotBlank(),
                        onCheckedChange = { on -> if (on) pickTime(ctx, ex?.time ?: "09:00") { time = it } else time = "" },
                        colors = SwitchDefaults.colors(checkedTrackColor = INK, checkedThumbColor = Color.White)
                    )
                }
                Dashed()
                if (!repeat) OptionRow("끝나는 날", right = if (end.isBlank()) "하루만" else longDate(LocalDate.parse(end))) { sheet = "end" }
            }
            Box(Modifier.padding(top = 12.dp)) { BarButton("확인", Modifier.fillMaxWidth(), filled = true) { sheet = "" } }
        }
    }

    // 카테고리 고르기
    PaperSheet(visible = sheet == "cat", onDismiss = { sheet = "" }) {
        SheetTitle("카테고리")
        OptionRow("없음", selected = data.cat(catId) == null) { catId = 0L; sheet = "" }
        data.cats.forEach { c -> OptionRow(c.name, selected = catId == c.id) { catId = c.id; sheet = "" } }
        OptionRow("+ 새 카테고리", color = ACCENT) { newCat = true }
    }

    if (newCat) NameDialog("새 카테고리", "", confirm = "추가", onDismiss = { newCat = false }) { name ->
        newCat = false
        vm.addCategory(name) { id -> catId = id }
        sheet = ""
    }
    if (confirmLeave) ConfirmDialog("저장하지 않고 닫을까요?", "지금까지 쓴 내용이 사라져요.", "닫기", { confirmLeave = false }) {
        confirmLeave = false
        onClose()
    }
    if (confirmDelete && ex != null) ConfirmDialog("삭제할까요?", "'${ex.title}'과 하위 작업, 노트, 완료 기록이 모두 지워져요.", "삭제", { confirmDelete = false }) {
        confirmDelete = false
        vm.deleteTask(ex.id)
        onClose()
    }
}

/** 반복: 안 함 / 매일 / 매주(요일) / 매월(날짜) + 끝나는 날 */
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
    FullPage {
        BackHeader("반복", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 24.dp)) {
            Text(
                if (repeat) "${repeatLabel(unit, weekdays, monthDays)} 반복돼요." else "반복하지 않아요.",
                fontSize = 14.sp, color = MUTED, modifier = Modifier.padding(vertical = 12.dp)
            )
            OptionRow("반복 안 함", selected = !repeat, onClick = onOff)
            OptionRow("매일", selected = daily) { onKind("DAY") }
            OptionRow("매주", selected = weekly) { if (!weekly) onKind("WEEK") }
            if (weekly) {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    // 일요일부터
                    listOf(6, 0, 1, 2, 3, 4, 5).forEach { i ->
                        val on = ((weekdays shr i) and 1) == 1
                        Box(
                            Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(22.dp))
                                .background(if (on) INK else SOFT)
                                .selectable(selected = on, role = Role.Checkbox) { onWeekday(i) },
                            contentAlignment = Alignment.Center
                        ) { Text(WEEKDAY_NAMES[i], fontSize = 15.sp, color = if (on) Color.White else if (i == 6) ACCENT else INK) }
                    }
                }
            }
            OptionRow("매월", selected = monthly) { if (!monthly) onKind("MONTH") }
            if (monthly) Box(Modifier.padding(vertical = 8.dp)) { DayGrid(monthDays, onMonthDay) }
            if (repeat) {
                SectionTitle("기간")
                OptionRow("계속 반복", selected = end.isBlank() && !picking) { picking = false; onEnd("") }
                OptionRow(
                    if (end.isBlank()) "끝나는 날 정하기" else "끝나는 날 · " + longDate(LocalDate.parse(end)),
                    selected = end.isNotBlank() || picking
                ) { picking = !picking }
                if (picking) {
                    val s = LocalDate.parse(start)
                    MonthCalendar(if (end.isBlank()) null else LocalDate.parse(end), today, null) { d ->
                        onEnd(maxOf(d, s).toString())
                        picking = false
                    }
                }
            }
        }
    }
}

/** 1~31일 중 여러 날을 고르는 칸. mask 의 bit0 = 1일 */
@Composable
private fun DayGrid(mask: Int, onToggle: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (r in 0 until 5) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (c in 0..6) {
                    val day = r * 7 + c + 1
                    if (day <= 31) {
                        val on = ((mask shr (day - 1)) and 1) == 1
                        Box(
                            Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(8.dp))
                                .background(if (on) INK else SOFT)
                                .clickable { onToggle(day) },
                            contentAlignment = Alignment.Center
                        ) { Text("$day", fontSize = 13.sp, color = if (on) Color.White else INK, textAlign = TextAlign.Center) }
                    } else Spacer(Modifier.weight(1f).height(40.dp))
                }
            }
        }
    }
}

/** 이 할 일의 알림. "기본"은 설정에서 정한 값을 따릅니다. */
@Composable
private fun AlarmPage(alarm: Int, settings: Settings, onPick: (Int) -> Unit, onBack: () -> Unit) {
    FullPage {
        BackHeader("알림", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 24.dp)) {
            Text(
                if (settings.notifOn) "시간을 정한 할 일에 알림이 와요." else "지금은 설정에서 앱 알림이 꺼져 있어요.",
                fontSize = 14.sp, color = MUTED, modifier = Modifier.padding(vertical = 12.dp)
            )
            OptionRow("기본", selected = alarm == -1, sub = "설정을 따라요 · " + leadLabel(settings.lead)) { onPick(-1) }
            OptionRow("알림 없음", selected = alarm == -2) { onPick(-2) }
            SectionTitle("직접 정하기")
            LEADS.forEach { (v, l) -> OptionRow(l, selected = alarm == v) { onPick(v) } }
        }
    }
}
