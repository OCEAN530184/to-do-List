package com.example.todo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.todo.R
import com.example.todo.data.Category
import com.example.todo.data.NoteFolder
import com.example.todo.data.Task
import com.example.todo.domain.Data
import com.example.todo.domain.isRepeat
import com.example.todo.domain.longDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 탭 위에 덮이는 화면들 */
sealed interface Page {
    data class TaskP(val id: Long?, val date: LocalDate, val defaults: TaskDefaults = TaskDefaults()) : Page
    data class NoteP(val id: Long?, val folder: Long) : Page
    data object SettingsP : Page
    data object CategoriesP : Page
    data object FoldersP : Page
    data object NotifP : Page
    data object SearchP : Page
}

/** 할 일이 목록에 보이는 날 (열어볼 때 쓰는 날짜) */
private fun dateFor(t: Task, today: LocalDate): LocalDate =
    if (t.unit == "NONE" || t.isRepeat()) today else t.startDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: today

@Composable
fun MainScreen(vm: TodoViewModel, openTaskId: Long?, onOpenHandled: () -> Unit, onRequestPerm: () -> Unit) {
    val data by vm.data.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val folders by vm.noteFolders.collectAsStateWithLifecycle()
    var today by remember { mutableStateOf(LocalDate.now()) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    var folder by rememberSaveable { mutableLongStateOf(0L) }
    var pages by remember { mutableStateOf(listOf<Page>()) }
    var sheet by remember { mutableStateOf("") }            // add / month / cat / folder
    var catMenu by remember { mutableStateOf<Category?>(null) }
    var folderMenu by remember { mutableStateOf<NoteFolder?>(null) }
    var dialog by remember { mutableStateOf("") }          // newCat / renameCat / deleteCat / newFolder / subFolder / renameFolder / deleteFolder

    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    fun push(p: Page) { pages = pages + p }
    fun pop() { pages = pages.dropLast(1) }

    // 끝내면 잠깐 "되돌리기"
    val toggle: (Task, LocalDate) -> Unit = { task, d ->
        val wasDone = data.isDone(task, d)
        vm.toggle(task, d)
        snackbar.currentSnackbarData?.dismiss()
        if (!wasDone) scope.launch {
            val r = snackbar.showSnackbar("'${task.title.take(14)}' 끝!", "되돌리기", duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed && vm.data.value.isDone(task, d)) vm.toggle(task, d)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            val now = LocalDate.now()
            if (now != today) {
                if (selected == today) selected = now
                today = now
            }
        }
    }
    LaunchedEffect(openTaskId) {
        if (openTaskId != null) {
            pages = listOf(Page.TaskP(openTaskId, today))
            onOpenHandled()
        }
    }
    BackHandler(enabled = tab != 0 && pages.isEmpty() && sheet.isEmpty() && !(tab == 2 && folder != 0L)) { tab = 0 }

    Box(Modifier.fillMaxSize().background(PAPER)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> TodayScreen(
                        data, today, selected, settings,
                        onSelect = { selected = it },
                        onPickMonth = { sheet = "month" },
                        onToggle = toggle,
                        onOpen = { t, d -> push(Page.TaskP(t.id, d)) },
                        onAllToday = { vm.moveTo(it, today) },
                        onSearch = { push(Page.SearchP) },
                        onSettings = { push(Page.SettingsP) }
                    )
                    1 -> SomedayScreen(
                        data, today,
                        onToggle = { toggle(it, today) },
                        onOpen = { push(Page.TaskP(it.id, today)) },
                        onReorder = { vm.reorder(it) },
                        onCategory = { catMenu = it; sheet = "cat" },
                        onAddCategory = { dialog = "newCat" },
                        onSearch = { push(Page.SearchP) }
                    )
                    else -> NotesScreen(
                        notes, folders, folder, today,
                        onFolder = { folder = it },
                        onOpen = { push(Page.NoteP(it.id, it.folderId)) },
                        onFolderMenu = { folderMenu = it; sheet = "folder" },
                        onNewFolder = { dialog = "newFolder" },
                        onSearch = { push(Page.SearchP) },
                        onToggleCheck = { n, line -> vm.toggleNoteCheck(n, line) }
                    )
                }
                // + 버튼: 할 일 탭은 빠른 추가, 메모 탭은 새 메모
                FloatingActionButton(
                    onClick = { if (tab == 2) push(Page.NoteP(null, folder)) else sheet = "add" },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 16.dp),
                    shape = CircleShape,
                    containerColor = INK,
                    contentColor = Color.White,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp)
                ) { PIcon(R.drawable.ic_plus, tint = Color.White, size = 24.dp) }
            }
            NavBar(tab) { tab = it }
        }

        // 덮이는 화면: 맨 위 하나만 그립니다.
        pages.lastOrNull()?.let { p ->
            // 먼저 등록해서, 화면 안쪽(할 일 · 메모 · 창)의 뒤로가기가 우선합니다.
            BackHandler(enabled = sheet.isEmpty()) { pop() }
            key(p) {
                when (p) {
                    is Page.TaskP -> {
                        val t = p.id?.let { id -> data.tasks.firstOrNull { it.id == id } }
                        if (p.id == null || t != null) TaskPage(t, p.date, p.defaults, data, today, settings, vm, toggle) { pop() }
                        else if (data !== Data.EMPTY) LaunchedEffect(p) { pop() }
                    }
                    is Page.NoteP -> NotePage(p.id, p.folder, notes, folders, vm) { pop() }
                    Page.SettingsP -> SettingsPage(
                        vm, settings, data, folders, onBack = { pop() },
                        onCategories = { push(Page.CategoriesP) },
                        onFolders = { push(Page.FoldersP) },
                        onNotif = { push(Page.NotifP) }
                    )
                    Page.CategoriesP -> CategoryPage(vm, data) { pop() }
                    Page.FoldersP -> FolderPage(vm, folders, notes) { pop() }
                    Page.NotifP -> NotifPage(settings, { f -> vm.updateSettings(true, f) }, onRequestPerm) { pop() }
                    Page.SearchP -> SearchPage(
                        data, notes, folders, today,
                        onTask = { push(Page.TaskP(it.id, dateFor(it, today))) },
                        onNote = { push(Page.NoteP(it.id, it.folderId)) },
                        onBack = { pop() }
                    )
                }
            }
        }

        // 빠른 추가
        PaperSheet(visible = sheet == "add", onDismiss = { sheet = "" }) {
            if (sheet == "add") {
                QuickAdd(
                    data = data,
                    today = today,
                    initial = if (tab == 1) null else selected,
                    onAdd = { task ->
                        vm.saveTask(task, null, emptyList(), emptyList())
                        sheet = ""
                        scope.launch {
                            snackbar.currentSnackbarData?.dismiss()
                            snackbar.showSnackbar("'${task.title.take(14)}' 적었어요", duration = SnackbarDuration.Short)
                        }
                    },
                    onDetail = { d -> sheet = ""; push(Page.TaskP(null, d.date ?: today, d)) }
                )
            }
        }

        // 달력으로 날짜 고르기
        PaperSheet(visible = sheet == "month", onDismiss = { sheet = "" }) {
            SheetTitle("날짜로 가기")
            key(selected, sheet == "month") { MonthCalendar(selected, today, data) { d -> selected = d; sheet = "" } }
            Box(Modifier.padding(top = 8.dp)) { BarButton("오늘", Modifier.fillMaxWidth()) { selected = today; sheet = "" } }
        }

        // 언젠가에서 카테고리 제목을 눌렀을 때
        PaperSheet(visible = sheet == "cat", onDismiss = { sheet = "" }) {
            catMenu?.let { c ->
                SheetTitle(c.name, "할 일 ${data.tasks.count { it.categoryId == c.id && it.unit == "NONE" && !data.isDone(it, today) }}")
                OptionRow("이름 바꾸기", icon = R.drawable.ic_pen) { sheet = ""; dialog = "renameCat" }
                OptionRow("순서 바꾸기", icon = R.drawable.ic_updown) { sheet = ""; push(Page.CategoriesP) }
                OptionRow("카테고리 삭제", icon = R.drawable.ic_trash, color = ACCENT) { sheet = ""; dialog = "deleteCat" }
                Text("삭제해도 할 일은 지워지지 않고 '카테고리 없음'으로 옮겨져요.", fontSize = 12.sp, color = MUTED, modifier = Modifier.padding(top = 10.dp))
            }
        }

        // 메모 폴더를 꾹 눌렀을 때
        PaperSheet(visible = sheet == "folder", onDismiss = { sheet = "" }) {
            folderMenu?.let { f ->
                SheetTitle(f.name, "메모 ${notes.count { it.folderId == f.id }}")
                OptionRow("이름 바꾸기", icon = R.drawable.ic_pen) { sheet = ""; dialog = "renameFolder" }
                OptionRow("안에 폴더 만들기", icon = R.drawable.ic_folder_plus) { sheet = ""; dialog = "subFolder" }
                OptionRow("순서 바꾸기", icon = R.drawable.ic_updown) { sheet = ""; push(Page.FoldersP) }
                OptionRow("폴더 삭제", icon = R.drawable.ic_trash, color = ACCENT) { sheet = ""; dialog = "deleteFolder" }
                Text("삭제해도 메모는 지워지지 않고 밖으로 나와요.", fontSize = 12.sp, color = MUTED, modifier = Modifier.padding(top = 10.dp))
            }
        }

        val c = catMenu
        val f = folderMenu
        when (dialog) {
            "newCat" -> NameDialog("새 카테고리", "", confirm = "추가", onDismiss = { dialog = "" }) { vm.addCategory(it); dialog = "" }
            "renameCat" -> if (c != null) NameDialog("카테고리 이름", c.name, onDismiss = { dialog = "" }) { vm.renameCategory(c, it); dialog = "" }
            "deleteCat" -> if (c != null) ConfirmDialog("'${c.name}' 카테고리를 지울까요?", "할 일은 지워지지 않고 '카테고리 없음'으로 옮겨져요.", "삭제", { dialog = "" }) {
                vm.deleteCategory(c)
                dialog = ""
            }
            "newFolder" -> NameDialog("새 폴더", "", confirm = "추가", onDismiss = { dialog = "" }) { vm.addNoteFolder(it, folder); dialog = "" }
            "subFolder" -> if (f != null) NameDialog("'${f.name}' 안에 새 폴더", "", confirm = "추가", onDismiss = { dialog = "" }) { vm.addNoteFolder(it, f.id); dialog = "" }
            "renameFolder" -> if (f != null) NameDialog("폴더 이름", f.name, onDismiss = { dialog = "" }) { vm.updateNoteFolder(f.copy(name = it)); dialog = "" }
            "deleteFolder" -> if (f != null) ConfirmDialog("'${f.name}' 폴더를 지울까요?", "안에 있던 메모와 폴더는 지워지지 않고 한 칸 밖으로 나와요.", "삭제", { dialog = "" }) {
                if (folder == f.id) folder = f.parentId
                vm.deleteNoteFolder(f)
                dialog = ""
            }
        }

        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 84.dp))
    }
}

@Composable
private fun NavBar(tab: Int, onTab: (Int) -> Unit) {
    Column {
        Box(Modifier.fillMaxWidth().height(1.dp).background(LINE))
        Row(Modifier.fillMaxWidth().height(64.dp).background(PAPER)) {
            listOf(R.drawable.ic_today to "오늘", R.drawable.ic_someday to "언젠가", R.drawable.ic_memo to "메모").forEachIndexed { i, (icon, label) ->
                val on = tab == i
                Column(
                    Modifier.weight(1f).fillMaxSize().selectable(selected = on, role = Role.Tab) { onTab(i) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    PIcon(icon, tint = if (on) ACCENT else MUTED, size = 22.dp)
                    Text(label, fontSize = 12.sp, color = if (on) ACCENT else MUTED, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                }
            }
        }
    }
}

/** 빠른 추가: 제목 한 줄 + 언제 */
@Composable
private fun QuickAdd(data: Data, today: LocalDate, initial: LocalDate?, onAdd: (Task) -> Unit, onDetail: (TaskDefaults) -> Unit) {
    var title by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(initial) }
    var importance by remember { mutableIntStateOf(0) }
    var picking by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(300)
        focus.requestFocus()
    }
    fun add() {
        if (title.isBlank()) return
        val d = date
        onAdd(
            Task(
                title = title.trim(),
                priority = importance,
                categoryId = 0L,
                unit = if (d == null) "NONE" else "DAY",
                mode = "DATE",
                startDate = d?.toString()
            )
        )
    }

    SheetTitle("할 일 적기")
    PlainField(
        title,
        { v -> if (v.contains("\n")) add() else title = v },
        "무엇을 할까요?",
        Modifier.focusRequester(focus).padding(vertical = 12.dp),
        size = 18.sp,
        singleLine = false
    )
    Dashed()
    val other = date != null && date != today && date != today.plusDays(1)
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Chip("오늘", date == today) { date = today; picking = false }
        Chip("내일", date == today.plusDays(1)) { date = today.plusDays(1); picking = false }
        Chip(if (other) shortLabel(date) else "날짜 고르기", other || picking) { picking = !picking }
        Chip("언젠가", date == null) { date = null; picking = false }
    }
    if (picking) MonthCalendar(date, today, data) { date = it; picking = false }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Chip("보통", importance == 0) { importance = 0 }
        Chip("중요", importance == 1, dots = if (importance == 1) 0 else 1) { importance = 1 }
        Chip("아주 중요", importance == 2, dots = if (importance == 2) 0 else 2) { importance = 2 }
    }
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BarButton("자세히 쓰기", Modifier.weight(1f)) { onDetail(TaskDefaults(title, date, 0L, importance)) }
        BarButton("적기", Modifier.weight(1f), filled = true, enabled = title.isNotBlank()) { add() }
    }
}

private fun shortLabel(d: LocalDate?): String = if (d == null) "" else "${d.monthValue}월 ${d.dayOfMonth}일"

/** 할 일과 메모를 한 번에 찾기 */
@Composable
private fun SearchPage(
    data: Data,
    notes: List<com.example.todo.data.Note>,
    folders: List<NoteFolder>,
    today: LocalDate,
    onTask: (Task) -> Unit,
    onNote: (com.example.todo.data.Note) -> Unit,
    onBack: () -> Unit
) {
    var q by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(250)
        focus.requestFocus()
    }
    val word = q.trim()
    val tasks = if (word.isEmpty()) emptyList() else data.tasks.filter { t ->
        t.title.contains(word, true) || data.memosOf(t).any { it.text.contains(word, true) } || data.subsOf(t).any { it.text.contains(word, true) }
    }
    val found = if (word.isEmpty()) emptyList() else notes.filter { it.title.contains(word, true) || it.body.contains(word, true) }
    FullPage {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 8.dp, end = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(R.drawable.ic_back, "뒤로", INK, onBack)
            BoxField(q, { q = it.replace("\n", "") }, "할 일 · 메모 찾기", Modifier.weight(1f).focusRequester(focus))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 24.dp)) {
            if (word.isNotEmpty() && tasks.isEmpty() && found.isEmpty()) Text("찾는 내용이 없어요.", fontSize = 14.sp, color = MUTED, modifier = Modifier.padding(vertical = 16.dp))
            if (tasks.isNotEmpty()) {
                SectionTitle("할 일 ${tasks.size}", top = 12.dp)
                tasks.forEach { t ->
                    val d = dateFor(t, today)
                    val where = if (t.unit == "NONE") "언젠가" else if (t.isRepeat()) "반복" else longDate(d)
                    OptionRow(t.title, right = where) { onTask(t) }
                }
            }
            if (found.isNotEmpty()) {
                SectionTitle("메모 ${found.size}")
                found.forEach { n ->
                    OptionRow(
                        n.title.ifBlank { "제목 없음" },
                        right = if (n.folderId == 0L) shortNoteDate(n.updatedAt, today) else pathName(n.folderId, folders)
                    ) { onNote(n) }
                }
            }
            Box(Modifier.size(1.dp))
        }
    }
}
