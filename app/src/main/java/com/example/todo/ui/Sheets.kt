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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
            Tomato(tomatoOf(p), size = 26.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                if (p == 0) "우선순위 없음" else QUADRANTS[p - 1],
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
            Text("${list.size}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.outline)
        },
        footer = {
            AppButton(onClick = onAdd, modifier = Modifier.weight(1f)) { Text("+ 여기에 추가") }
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
            AppOutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) { Text("수정") }
            AppButton(onClick = onToggleTask, modifier = Modifier.weight(1f)) { Text(if (done) "완료 취소" else "완료") }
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
                    val sd = data.subIsDone(task, s, d)
                    TomatoCheck(sd, tomatoOf(task.priority)) { onToggleSub(s) }
                    Text(
                        s.text,
                        textDecoration = if (sd) TextDecoration.LineThrough else null,
                        color = if (sd) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        if (memos.isNotEmpty()) {
            SectionLabel("노트")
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
                AppButton(onClick = { pickTime(ctx, settings.morningTime) { t -> onChange { it.copy(morningTime = t) } } }) {
                    Text(settings.morningTime)
                }
            }
            SwitchRow("저녁 리마인더", "아직 못 한 할 일이 있으면 알려줘요", settings.eveningOn) { v -> onChange { it.copy(eveningOn = v) } }
            if (settings.eveningOn) {
                AppButton(onClick = { pickTime(ctx, settings.eveningTime) { t -> onChange { it.copy(eveningTime = t) } } }) {
                    Text(settings.eveningTime)
                }
            }

            SectionLabel("방해 금지")
            SwitchRow("방해 금지 시간", "이 시간에는 알림을 보내지 않아요", settings.dndOn) { v -> onChange { it.copy(dndOn = v) } }
            if (settings.dndOn) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppButton(onClick = { pickTime(ctx, settings.dndStart) { t -> onChange { it.copy(dndStart = t) } } }) {
                        Text(settings.dndStart)
                    }
                    Text("~")
                    AppButton(onClick = { pickTime(ctx, settings.dndEnd) { t -> onChange { it.copy(dndEnd = t) } } }) {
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
                AppButton(onClick = {
                    onRequestPerm()
                    enabled = NotificationManagerCompat.from(ctx).areNotificationsEnabled()
                }) { Text("권한 요청") }
                AppButton(onClick = {
                    val i = Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(i)
                }) { Text("시스템 알림 설정") }
            }
            ChipRow {
                if (!exactOk && Build.VERSION.SDK_INT >= 31) {
                    AppButton(onClick = {
                        val i = Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                            .setData(Uri.parse("package:" + ctx.packageName))
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        ctx.startActivity(i)
                    }) { Text("정확한 알람 허용") }
                }
                AppButton(onClick = {
                    val i = Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(i)
                }) { Text("배터리 최적화") }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppButton(
                    onClick = { Notifier.show(ctx, settings, "테스트 알림", "이렇게 알림이 와요", null, 9999) },
                    modifier = Modifier.weight(1f)
                ) { Text("바로 테스트") }
                AppButton(
                    onClick = {
                        NotifScheduler.scheduleTest(ctx)
                        info = "10초 뒤에 알림이 와요. 앱을 닫고 기다려 보세요."
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("10초 뒤 테스트") }
            }
            if (info != null) {
                Text(info ?: "", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}
