package com.example.todo.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.todo.R
import com.example.todo.data.Category
import com.example.todo.data.Note
import com.example.todo.data.NoteFolder
import com.example.todo.data.Settings
import com.example.todo.domain.Data
import com.example.todo.notify.NotifScheduler
import com.example.todo.notify.Notifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val FONT_SIZES = listOf(90 to "작게", 100 to "보통", 115 to "크게", 130 to "아주 크게")

fun fontLabel(v: Int): String = FONT_SIZES.firstOrNull { it.first == v }?.second ?: "$v%"

/** 설정 (오늘 화면 오른쪽 위 톱니바퀴) */
@Composable
fun SettingsPage(
    vm: TodoViewModel,
    settings: Settings,
    data: Data,
    folders: List<NoteFolder>,
    onBack: () -> Unit,
    onCategories: () -> Unit,
    onFolders: () -> Unit,
    onNotif: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<Uri?>(null) }
    var sheet by remember { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val text = vm.exportJson()
                    ctx.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                    true
                } catch (e: Exception) {
                    false
                }
            }
            message = if (ok) "백업 파일을 저장했어요" else "백업에 실패했어요"
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingImport = uri
    }

    FullPage {
        BackHeader("설정", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 24.dp)) {
            SectionTitle("정리", top = 14.dp)
            OptionRow("카테고리 관리", right = "${data.cats.size}개", onClick = onCategories)
            OptionRow("메모 폴더 관리", right = "${folders.size}개", onClick = onFolders)

            SectionTitle("알림")
            OptionRow("알림 설정", right = if (settings.notifOn) "켜짐" else "꺼짐", onClick = onNotif)
            OptionRow("기본 알림", right = leadLabel(settings.lead)) { sheet = "lead" }
            OptionRow("밀린 일 알려주기", right = if (settings.morningOn) "아침 " + timeLabel(settings.morningTime) else "안 함") { sheet = "morning" }

            SectionTitle("보기")
            OptionRow("글씨 크기", right = fontLabel(settings.fontScale)) { sheet = "font" }
            OptionRow("한 주 시작", right = if (settings.weekMonday) "월요일" else "일요일") {
                vm.updateSettings { it.copy(weekMonday = !it.weekMonday) }
            }
            OptionRow("끝낸 일", right = if (settings.doneToBottom) "아래로 내리기" else "그 자리에 두기") {
                vm.updateSettings(false) { it.copy(doneToBottom = !it.doneToBottom) }
            }

            SectionTitle("데이터")
            OptionRow("백업하기", sub = "할 일 · 메모 · 설정을 파일로 저장해요") { exportLauncher.launch("memory-note-backup.json") }
            OptionRow("백업에서 불러오기", sub = "지금 데이터가 백업 파일 내용으로 바뀌어요") { importLauncher.launch(arrayOf("*/*")) }
            if (message != null) Text(message ?: "", fontSize = 14.sp, color = ACCENT, modifier = Modifier.padding(top = 12.dp))
        }
    }

    PaperSheet(visible = sheet.isNotEmpty(), onDismiss = { sheet = "" }) {
        when (sheet) {
            "font" -> {
                SheetTitle("글씨 크기")
                FONT_SIZES.forEach { (v, l) ->
                    OptionRow(l, selected = settings.fontScale == v) { vm.updateSettings(false) { it.copy(fontScale = v) }; sheet = "" }
                }
            }
            "lead" -> {
                SheetTitle("기본 알림", "시간을 정한 할 일")
                listOf(0, 5, 10, 30, 60).forEach { v ->
                    OptionRow(leadLabel(v), selected = settings.lead == v) { vm.updateSettings { it.copy(lead = v) }; sheet = "" }
                }
            }
            "morning" -> {
                SheetTitle("밀린 일 알려주기", "아침에 오늘 할 일과 함께")
                OptionRow("안 함", selected = !settings.morningOn) { vm.updateSettings { it.copy(morningOn = false) }; sheet = "" }
                OptionRow("알려주기", selected = settings.morningOn, right = timeLabel(settings.morningTime)) {
                    pickTime(ctx, settings.morningTime) { t -> vm.updateSettings { it.copy(morningOn = true, morningTime = t) } }
                    sheet = ""
                }
            }
        }
    }

    val uri = pendingImport
    if (uri != null) ConfirmDialog("불러올까요?", "지금 데이터가 백업 파일의 내용으로 모두 바뀌어요.", "불러오기", { pendingImport = null }) {
        pendingImport = null
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                try {
                    ctx.contentResolver.openInputStream(uri)?.use { String(it.readBytes(), Charsets.UTF_8) }
                } catch (e: Exception) {
                    null
                }
            }
            message = if (text != null && vm.importJson(text)) "불러오기를 마쳤어요" else "올바른 백업 파일이 아니에요"
        }
    }
}

/** 카테고리 관리: 이름 바꾸기 · 끌어서 순서 · 추가 · 삭제 */
@Composable
fun CategoryPage(vm: TodoViewModel, data: Data, onBack: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Category?>(null) }
    var deleting by remember { mutableStateOf<Category?>(null) }
    FullPage {
        BackHeader("카테고리 관리", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(top = 6.dp, bottom = 24.dp)) {
            if (data.cats.isEmpty()) Text("아직 카테고리가 없어요.", fontSize = 14.sp, color = MUTED, modifier = Modifier.padding(vertical = 12.dp))
            ReorderList(data.cats, { it.id }, { vm.reorderCategories(it) }) { c ->
                val n = data.tasks.count { it.categoryId == c.id }
                ManageRow(c.name, "할 일 $n", onEdit = { editing = c })
            }
            Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BoxField(name, { name = it.replace("\n", "") }, "새 카테고리 이름", Modifier.weight(1f))
                BarButton("추가", Modifier, filled = true, enabled = name.isNotBlank()) {
                    vm.addCategory(name.trim())
                    name = ""
                }
            }
            Text("꾹 눌러 끌면 순서가 바뀌어요. 언젠가 화면의 순서도 같이 바뀌어요.", fontSize = 12.sp, color = MUTED, modifier = Modifier.padding(top = 12.dp))
        }
    }
    editing?.let { c ->
        NameDialog("카테고리 이름", c.name, onDismiss = { editing = null }, onDelete = { editing = null; deleting = c }) {
            vm.renameCategory(c, it)
            editing = null
        }
    }
    deleting?.let { c ->
        ConfirmDialog("'${c.name}' 카테고리를 지울까요?", "할 일은 지워지지 않고 '카테고리 없음'으로 옮겨져요.", "삭제", { deleting = null }) {
            vm.deleteCategory(c)
            deleting = null
        }
    }
}

/** 메모 폴더 관리: 같은 자리에 있는 폴더끼리 순서를 바꿉니다. */
@Composable
fun FolderPage(vm: TodoViewModel, folders: List<NoteFolder>, notes: List<Note>, onBack: () -> Unit) {
    var editing by remember { mutableStateOf<NoteFolder?>(null) }
    var deleting by remember { mutableStateOf<NoteFolder?>(null) }
    var adding by remember { mutableStateOf(false) }
    FullPage {
        BackHeader("메모 폴더 관리", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(top = 6.dp, bottom = 24.dp)) {
            if (folders.isEmpty()) Text("아직 폴더가 없어요.", fontSize = 14.sp, color = MUTED, modifier = Modifier.padding(vertical = 12.dp))
            val parents = listOf(0L) + folders.map { it.id }
            parents.forEach { pid ->
                val group = folders.filter { it.parentId == pid }
                if (group.isNotEmpty()) {
                    if (pid != 0L) SectionTitle(pathName(pid, folders) + " 안", MUTED)
                    ReorderList(group, { it.id }, { vm.reorderFolders(it) }) { f ->
                        ManageRow(f.name, "메모 ${notes.count { it.folderId == f.id }}", onEdit = { editing = f })
                    }
                }
            }
            Box(Modifier.padding(top = 12.dp)) { SmallTextButton("+ 새 폴더", MUTED) { adding = true } }
            Text("꾹 눌러 끌면 순서가 바뀌어요.", fontSize = 12.sp, color = MUTED, modifier = Modifier.padding(top = 8.dp))
        }
    }
    if (adding) NameDialog("새 폴더", "", confirm = "추가", onDismiss = { adding = false }) {
        vm.addNoteFolder(it, 0L)
        adding = false
    }
    editing?.let { f ->
        NameDialog("폴더 이름", f.name, onDismiss = { editing = null }, onDelete = { editing = null; deleting = f }) {
            vm.updateNoteFolder(f.copy(name = it))
            editing = null
        }
    }
    deleting?.let { f ->
        ConfirmDialog("'${f.name}' 폴더를 지울까요?", "안에 있던 메모와 폴더는 지워지지 않고 한 칸 밖으로 나와요.", "삭제", { deleting = null }) {
            vm.deleteNoteFolder(f)
            deleting = null
        }
    }
}

@Composable
private fun ManageRow(name: String, info: String, onEdit: () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(name, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(info, fontSize = 13.sp, color = MUTED)
            IconBtn(R.drawable.ic_pen, "$name 이름 바꾸기", onClick = onEdit)
            Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) { PIcon(R.drawable.ic_drag, tint = Color(0xFFB5ADA3), size = 18.dp) }
        }
        Dashed()
    }
}

@Composable
private fun SwitchLine(label: String, sub: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                Text(label, fontSize = 16.sp)
                if (sub != null) Text(sub, fontSize = 13.sp, color = MUTED)
            }
            Switch(
                checked = checked, onCheckedChange = onChange,
                colors = SwitchDefaults.colors(checkedTrackColor = INK, checkedThumbColor = Color.White)
            )
        }
        Dashed()
    }
}

/** 알림 설정 */
@Composable
fun NotifPage(settings: Settings, onChange: ((Settings) -> Settings) -> Unit, onRequestPerm: () -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var enabled by remember { mutableStateOf(NotificationManagerCompat.from(ctx).areNotificationsEnabled()) }
    var info by remember { mutableStateOf<String?>(null) }
    val next by produceState("확인 중…", settings) { value = NotifScheduler.nextInfo(ctx) }
    var exactOk by remember { mutableStateOf(NotifScheduler.canExact(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        enabled = NotificationManagerCompat.from(ctx).areNotificationsEnabled()
        exactOk = NotifScheduler.canExact(ctx)
    }
    fun open(i: Intent) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
    }

    FullPage {
        BackHeader("알림 설정", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 24.dp)) {
            SwitchLine("알림 받기", "끄면 모든 알림이 멈춰요", settings.notifOn) { v -> onChange { it.copy(notifOn = v) } }
            if (settings.notifOn) {
                SectionTitle("알림 방식")
                SwitchLine("소리", null, settings.sound) { v -> onChange { it.copy(sound = v) } }
                if (settings.sound) Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("NOTIFICATION" to "알림음", "ALARM" to "알람음", "RINGTONE" to "벨소리").forEach { (v, l) ->
                        Chip(l, settings.soundKind == v) { onChange { it.copy(soundKind = v) } }
                    }
                }
                SwitchLine("진동", null, settings.vibrate) { v -> onChange { it.copy(vibrate = v) } }

                SectionTitle("다시 알림")
                Text("끝낼 때까지 최대 3번 더 알려줘요", fontSize = 13.sp, color = MUTED)
                Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "안 함", 5 to "5분", 10 to "10분", 15 to "15분").forEach { (v, l) ->
                        Chip(l, settings.snooze == v) { onChange { it.copy(snooze = v) } }
                    }
                }

                SectionTitle("요약")
                SwitchLine("아침 요약", "오늘 할 일과 밀린 일 · " + timeLabel(settings.morningTime), settings.morningOn) { v -> onChange { it.copy(morningOn = v) } }
                if (settings.morningOn) OptionRow("아침 요약 시간", right = timeLabel(settings.morningTime)) {
                    pickTime(ctx, settings.morningTime) { t -> onChange { it.copy(morningTime = t) } }
                }
                SwitchLine("저녁 알림", "아직 못 한 일이 있으면 · " + timeLabel(settings.eveningTime), settings.eveningOn) { v -> onChange { it.copy(eveningOn = v) } }
                if (settings.eveningOn) OptionRow("저녁 알림 시간", right = timeLabel(settings.eveningTime)) {
                    pickTime(ctx, settings.eveningTime) { t -> onChange { it.copy(eveningTime = t) } }
                }

                SectionTitle("방해 금지")
                SwitchLine("방해 금지 시간", "이 시간에는 알림을 보내지 않아요", settings.dndOn) { v -> onChange { it.copy(dndOn = v) } }
                if (settings.dndOn) {
                    OptionRow("시작", right = timeLabel(settings.dndStart)) { pickTime(ctx, settings.dndStart) { t -> onChange { it.copy(dndStart = t) } } }
                    OptionRow("끝", right = timeLabel(settings.dndEnd)) { pickTime(ctx, settings.dndEnd) { t -> onChange { it.copy(dndEnd = t) } } }
                }

                SectionTitle("알림이 안 올 때")
                Text(
                    "다음 알림: $next\n" + (if (enabled) "알림 권한: 허용됨" else "알림 권한: 꺼져 있어요") + "\n" +
                        (if (exactOk) "정확한 알람: 허용됨" else "정확한 알람: 허용 안 됨 (알림이 늦을 수 있어요)"),
                    fontSize = 13.sp, color = MUTED, lineHeight = 20.sp, modifier = Modifier.padding(vertical = 6.dp)
                )
                OptionRow("권한 요청하기") {
                    onRequestPerm()
                    enabled = NotificationManagerCompat.from(ctx).areNotificationsEnabled()
                }
                OptionRow("휴대폰 알림 설정 열기") {
                    open(
                        Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                    )
                }
                if (!exactOk && Build.VERSION.SDK_INT >= 31) OptionRow("정확한 알람 허용하기") {
                    open(Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(Uri.parse("package:" + ctx.packageName)))
                }
                OptionRow("배터리 최적화 설정") { open(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BarButton("바로 테스트", Modifier.weight(1f)) { Notifier.show(ctx, settings, "테스트 알림", "이렇게 알림이 와요", null, 9999) }
                    BarButton("10초 뒤 테스트", Modifier.weight(1f)) {
                        NotifScheduler.scheduleTest(ctx)
                        info = "10초 뒤에 알림이 와요. 앱을 닫고 기다려 보세요."
                    }
                }
                if (info != null) Text(info ?: "", fontSize = 13.sp, color = ACCENT, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}
