package com.example.todo.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.produceState
import android.app.AlarmManager
import android.net.Uri
import android.os.Build
import com.example.todo.notify.NotifScheduler
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import com.example.todo.data.Settings
import com.example.todo.data.Task
import com.example.todo.domain.Data
import com.example.todo.domain.QUADRANTS
import com.example.todo.domain.QUADRANT_HINTS
import com.example.todo.domain.TIME_ORDER
import com.example.todo.domain.WEEKDAY_NAMES
import com.example.todo.domain.describeSchedule
import com.example.todo.domain.occursOn
import com.example.todo.domain.unitLabel
import com.example.todo.notify.Notifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.time.LocalDate
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.Color

@Composable
fun QuadrantSheet(
    p: Int,
    data: Data,
    today: LocalDate,
    onOpen: (Task) -> Unit,
    onToggle: (Task) -> Unit,
    onAdd: () -> Unit
) {
    val list = quadrantTasks(data, p, today)
    SheetBody(
        header = {
            Tomato(tomatoColor(p), size = 26.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                if (p == 0) "우선순위 없음" else QUADRANTS[p - 1],
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
            Text("${list.size}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.outline)
        },
        footer = {
            Button(onClick = onAdd, modifier = Modifier.weight(1f)) { Text("+ 여기에 추가") }
        }
    ) {
        if (p != 0 || list.isNotEmpty()) {
            Text(
                if (p == 0) "눌러서 수정하면 우선순위를 정할 수 있어요" else QUADRANT_HINTS[p - 1],
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.outline
            )
        }
        if (list.isEmpty()) EmptyText()
        list.forEach { t ->
            TaskRow(t, data, null, today, onToggle = { onToggle(t) }, onClick = { onOpen(t) })
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
fun DetailSheet(
    task: Task,
    date: LocalDate?,
    data: Data,
    today: LocalDate,
    onBack: (() -> Unit)?,
    onToggleTask: () -> Unit,
    onToggleSub: (com.example.todo.data.SubTask) -> Unit,
    onEdit: () -> Unit
) {
    val d = date ?: today
    val done = data.isDone(task, d)
    val cat = data.cat(task.categoryId)
    val subs = data.subsOf(task)
    val memos = data.memosOf(task)
    val log = data.doneDates(task)
    SheetBody(
        header = {
            if (onBack != null) TextButton(onClick = onBack) { Text("‹ 뒤로") }
            else Text("할 일", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.outline)
        },
        footer = {
            OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) { Text("수정") }
            Button(onClick = onToggleTask, modifier = Modifier.weight(1f)) { Text(if (done) "완료 취소" else "완료") }
        }
    ) {
        Text(
            task.title,
            style = MaterialTheme.typography.titleLarge,
            textDecoration = if (done) TextDecoration.LineThrough else null,
            color = if (done) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface
        )
        Text(
            listOfNotNull(cat?.name, (if (task.priority in 1..4) QUADRANTS[task.priority - 1] else "우선순위 없음"), "${task.unitLabel()} 단위")
                .joinToString(" · "),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.outline
        )
        SectionLabel("언제")
        Text(describeSchedule(task) + (task.time?.let { " · $it" } ?: ""))
        if (subs.isNotEmpty()) {
            SectionLabel("하위 작업")
            subs.forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TomatoCheck(s.done, tomatoColor(task.priority)) { onToggleSub(s) }
                    Text(
                        s.text,
                        textDecoration = if (s.done) TextDecoration.LineThrough else null,
                        color = if (s.done) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        if (memos.isNotEmpty()) {
            SectionLabel("메모")
            memos.forEach { m ->
                Text(
                    m.text,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(18.dp))
                        .padding(14.dp)
                )
            }
        }
        if (log.isNotEmpty()) {
            SectionLabel("완료 기록")
            Text(
                log.joinToString(", ") { if (it == "all") "완료" else it },
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

private data class SubDraft(val text: String, val done: Boolean)

@Composable
fun EditSheet(
    existing: Task?,
    defaultPriority: Int,
    defaultDate: LocalDate?,
    data: Data,
    today: LocalDate,
    onSave: (Task, Task?, List<String>, List<Pair<String, Boolean>>) -> Unit,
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
    var repeat by remember { mutableStateOf(ex != null && ex.mode == "REPEAT") }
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
    val subs = remember {
        mutableStateListOf<SubDraft>().also { l ->
            if (ex != null) data.subsOf(ex).forEach { l.add(SubDraft(it.text, it.done)) }
        }
    }
    val memos = remember {
        mutableStateListOf<String>().also { l ->
            if (ex != null) data.memosOf(ex).forEach { l.add(it.text) }
        }
    }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }

    // 쓰던 내용이 있으면 닫기 전에 한 번 물어봅니다.
    val now = listOf(title, priority, catId, unit, repeat, weekdays, monthDays, start, end, time, subs.toList(), memos.toList())
    val before = remember { now }
    val leave: () -> Unit = { if (now != before) confirmLeave = true else onCancel() }
    BackHandler { leave() }

    val titleFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (ex == null) {
            delay(350)
            titleFocus.requestFocus()
        }
    }
    val timeOk = time.isBlank() || Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(time)

    val save: () -> Unit = {
        val rep = repeat && unit != "NONE"
        val s = if (unit != "NONE") start else null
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
            time = time.ifBlank { null }
        )
        onSave(
            task, ex,
            memos.filter { it.isNotBlank() },
            subs.filter { it.text.isNotBlank() }.map { it.text to it.done }
        )
        onDone()
    }

    SheetBody(
        fill = true,
        header = {
            TextButton(onClick = leave) { Text("‹ 뒤로") }
            Text(
                if (ex == null) "새 할 일" else "할 일 수정",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
            if (ex != null) TextButton(onClick = { confirmDelete = true }) { Text("삭제", color = RED) }
        },
        // 취소 · 저장은 스크롤과 상관없이 항상 아래에 보입니다.
        footer = {
            CancelButton(modifier = Modifier.weight(1f), onClick = leave)
            Button(enabled = title.isNotBlank() && timeOk, modifier = Modifier.weight(1f), onClick = save) { Text("저장") }
        }
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it.replace("\n", "") },
            label = { Text("제목") },
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().focusRequester(titleFocus)
        )

        SectionLabel("우선순위")
        ChipRow {
            AppChip("없음", priority == 0) { priority = 0 }
            (1..4).forEach { p -> AppChip(QUADRANTS[p - 1], priority == p) { priority = p } }
        }
        if (priority in 1..4) {
            Text(QUADRANT_HINTS[priority - 1], fontSize = 13.sp, color = MaterialTheme.colorScheme.outline)
        }

        SectionLabel("카테고리")
        ChipRow { data.cats.forEach { c -> AppChip(c.name, catId == c.id, dotColor = c.color) { catId = c.id } } }

        SectionLabel("단위")
        ChipRow {
            listOf("MONTH" to "월", "WEEK" to "주", "DAY" to "일", "NONE" to "무기한").forEach { (v, l) ->
                AppChip(l, unit == v) { unit = v }
            }
        }

        if (unit != "NONE") {
            SectionLabel("방식")
            ChipRow {
                AppChip("반복", repeat) { repeat = true }
                AppChip("날짜 지정", !repeat) { repeat = false }
            }
            if (repeat) {
                if (unit == "MONTH") {
                    SectionLabel("매월 며칠 (여러 날 선택 가능, 선택 없으면 매일)")
                    DayGrid(monthDays) { day -> monthDays = monthDays xor (1 shl (day - 1)) }
                } else {
                    SectionLabel("요일 (선택 없으면 매일)")
                    ChipRow {
                        WEEKDAY_NAMES.forEachIndexed { i, n ->
                            AppChip(n, ((weekdays shr i) and 1) == 1) { weekdays = weekdays xor (1 shl i) }
                        }
                    }
                }
            }
            if (!repeat) {
                SectionLabel("날짜")
                ChipRow {
                    listOf("오늘" to today, "내일" to today.plusDays(1), "다음 주" to today.plusWeeks(1)).forEach { (l, d) ->
                        AppChip(l, start == d.toString() && end.isBlank()) { start = d.toString(); end = "" }
                    }
                }
            }
            SectionLabel(if (repeat) "반복 기간 (종료일을 비우면 계속 반복)" else "시작일 ~ 종료일 (하루면 종료일 비움)")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { pickDate(ctx, LocalDate.parse(start)) {
                    start = it.toString()
                    if (end.isNotBlank() && end < start) end = ""
                } }) { Text(start) }
                Text("~")
                OutlinedButton(onClick = {
                    pickDate(ctx, if (end.isBlank()) LocalDate.parse(start) else LocalDate.parse(end)) { end = maxOf(it.toString(), start) }
                }) { Text(if (end.isBlank()) (if (repeat) "계속" else "종료일 없음") else end) }
                if (end.isNotBlank()) TextButton(onClick = { end = "" }) { Text("지우기") }
            }
        }

        SectionLabel("시간 (선택)")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { pickTime(ctx, time.ifBlank { null }) { time = it } }) {
                Text(if (time.isBlank()) "시간 없음" else time)
            }
            if (time.isNotBlank()) TextButton(onClick = { time = "" }) { Text("지우기") }
        }

        SectionLabel("하위 작업")
        subs.forEachIndexed { i, s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                TomatoCheck(s.done, tomatoColor(priority)) { subs[i] = subs[i].copy(done = !s.done) }
                OutlinedTextField(
                    value = s.text,
                    onValueChange = { subs[i] = subs[i].copy(text = it.replace("\n", "")) },
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { subs.removeAt(i) }) { Text("✕", color = MaterialTheme.colorScheme.outline) }
            }
        }
        OutlinedButton(onClick = { subs.add(SubDraft("", false)) }, shape = RoundedCornerShape(20.dp)) { Text("+ 하위 작업") }

        SectionLabel("메모")
        memos.forEachIndexed { i, m ->
            Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(bottom = 6.dp)) {
                OutlinedTextField(
                    value = m,
                    onValueChange = { memos[i] = it },
                    minLines = 3,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { memos.removeAt(i) }) { Text("✕") }
            }
        }
        OutlinedButton(onClick = { memos.add("") }, shape = RoundedCornerShape(20.dp)) { Text("+ 메모") }

    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("저장하지 않고 닫을까요?") },
            text = { Text("지금까지 쓴 내용이 사라져요.") },
            dismissButton = { CancelButton("계속 쓰기") { confirmLeave = false } },
            confirmButton = { Button(onClick = { confirmLeave = false; onCancel() }) { Text("닫기") } }
        )
    }
    if (confirmDelete && ex != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("삭제할까요?") },
            text = { Text("'${ex.title}' 과(와) 메모, 완료 기록이 모두 지워져요.") },
            dismissButton = { CancelButton(onClick = { confirmDelete = false }) },
            confirmButton = {
                Button(onClick = { confirmDelete = false; onDelete(ex.id) }, shape = RoundedCornerShape(20.dp)) { Text("삭제") }
            }
        )
    }
}

@Composable
private fun SwitchRow(label: String, sub: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label)
            if (sub != null) Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun NotifSheet(settings: Settings, onChange: ((Settings) -> Settings) -> Unit, onRequestPerm: () -> Unit) {
    val ctx = LocalContext.current
    var enabled by remember { mutableStateOf(NotificationManagerCompat.from(ctx).areNotificationsEnabled()) }
    var info by remember { mutableStateOf<String?>(null) }
    val next by produceState("확인 중…", settings) { value = NotifScheduler.nextInfo(ctx) }
    var exactOk by remember { mutableStateOf(NotifScheduler.canExact(ctx)) }
    // 시스템 설정에서 바꾸고 돌아오면 바로 다시 확인합니다.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        enabled = NotificationManagerCompat.from(ctx).areNotificationsEnabled()
        exactOk = NotifScheduler.canExact(ctx)
    }

    Column(Modifier.fillMaxWidth()) {
        Text("알림 설정", style = MaterialTheme.typography.titleLarge)
        SwitchRow("알림 받기", "끄면 모든 알림이 멈춰요", settings.notifOn) { v -> onChange { it.copy(notifOn = v) } }

        if (settings.notifOn) {
            SectionLabel("알림 방식")
            SwitchRow("소리", null, settings.sound) { v -> onChange { it.copy(sound = v) } }
            if (settings.sound) {
                ChipRow {
                    listOf("NOTIFICATION" to "알림음", "ALARM" to "알람음", "RINGTONE" to "벨소리").forEach { (v, l) ->
                        AppChip(l, settings.soundKind == v) { onChange { it.copy(soundKind = v) } }
                    }
                }
            }
            SwitchRow("진동", null, settings.vibrate) { v -> onChange { it.copy(vibrate = v) } }

            SectionLabel("알림 시점 (시간을 정한 할 일)")
            ChipRow {
                listOf(0 to "정시", 5 to "5분 전", 10 to "10분 전", 30 to "30분 전", 60 to "1시간 전").forEach { (v, l) ->
                    AppChip(l, settings.lead == v) { onChange { it.copy(lead = v) } }
                }
            }

            SectionLabel("알림 대상")
            ChipRow {
                listOf(4 to "전체", 2 to "지금 따기 · 얼른 솎기", 1 to "지금 따기만").forEach { (v, l) ->
                    AppChip(l, settings.minPriority == v) { onChange { it.copy(minPriority = v) } }
                }
            }

            SectionLabel("다시 알림 (완료할 때까지, 최대 3번)")
            ChipRow {
                listOf(0 to "안 함", 5 to "5분", 10 to "10분", 15 to "15분").forEach { (v, l) ->
                    AppChip(l, settings.snooze == v) { onChange { it.copy(snooze = v) } }
                }
            }

            SectionLabel("요약 알림")
            SwitchRow("아침 요약", "오늘 할 일 개수를 알려줘요", settings.morningOn) { v -> onChange { it.copy(morningOn = v) } }
            if (settings.morningOn) {
                Button(onClick = { pickTime(ctx, settings.morningTime) { t -> onChange { it.copy(morningTime = t) } } }) {
                    Text(settings.morningTime)
                }
            }
            SwitchRow("저녁 리마인더", "아직 못 한 할 일이 있으면 알려줘요", settings.eveningOn) { v -> onChange { it.copy(eveningOn = v) } }
            if (settings.eveningOn) {
                Button(onClick = { pickTime(ctx, settings.eveningTime) { t -> onChange { it.copy(eveningTime = t) } } }) {
                    Text(settings.eveningTime)
                }
            }

            SectionLabel("방해 금지")
            SwitchRow("방해 금지 시간", "이 시간에는 알림을 보내지 않아요", settings.dndOn) { v -> onChange { it.copy(dndOn = v) } }
            if (settings.dndOn) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { pickTime(ctx, settings.dndStart) { t -> onChange { it.copy(dndStart = t) } } }) {
                        Text(settings.dndStart)
                    }
                    Text("~")
                    Button(onClick = { pickTime(ctx, settings.dndEnd) { t -> onChange { it.copy(dndEnd = t) } } }) {
                        Text(settings.dndEnd)
                    }
                }
            }

            SectionLabel("알림이 안 올 때 확인하기")
            Text("다음 예약 알림: $next", fontSize = 13.sp)
            Spacer(Modifier.height(4.dp))
            Text(
                (if (enabled) "알림 권한: 허용됨" else "알림 권한: 꺼져 있어요") + "\n" +
                    (if (exactOk) "정확한 알람: 허용됨" else "정확한 알람: 허용 안 됨 (알림이 늦을 수 있어요)"),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.outline
            )
            ChipRow {
                Button(onClick = {
                    onRequestPerm()
                    enabled = NotificationManagerCompat.from(ctx).areNotificationsEnabled()
                }) { Text("권한 요청") }
                Button(onClick = {
                    val i = Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(i)
                }) { Text("시스템 알림 설정") }
            }
            ChipRow {
                if (!exactOk && Build.VERSION.SDK_INT >= 31) {
                    Button(onClick = {
                        val i = Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                            .setData(Uri.parse("package:" + ctx.packageName))
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        ctx.startActivity(i)
                    }) { Text("정확한 알람 허용") }
                }
                Button(onClick = {
                    val i = Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(i)
                }) { Text("배터리 최적화") }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { Notifier.show(ctx, settings, "테스트 알림", "이렇게 알림이 와요", null, 9999) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(20.dp)
                ) { Text("바로 테스트") }
                Button(
                    onClick = {
                        NotifScheduler.scheduleTest(ctx)
                        info = "10초 뒤에 알림이 와요. 앱을 닫고 기다려 보세요."
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(20.dp)
                ) { Text("10초 뒤 테스트") }
            }
            if (info != null) {
                Text(info ?: "", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}
