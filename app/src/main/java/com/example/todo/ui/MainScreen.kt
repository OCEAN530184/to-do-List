package com.example.todo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.todo.R
import com.example.todo.data.Task
import com.example.todo.domain.Data
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

sealed interface Route {
    data class Quadrant(val p: Int) : Route
    data class Detail(val taskId: Long, val date: LocalDate?) : Route
}

/** 할 일 추가/수정 창을 열어 달라는 요청 */
data class EditRequest(val taskId: Long?, val priority: Int = 0, val date: LocalDate? = null)

@Composable
fun MainScreen(vm: TodoViewModel, openTaskId: Long?, onOpenHandled: () -> Unit, onRequestPerm: () -> Unit) {
    val data by vm.data.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var today by remember { mutableStateOf(LocalDate.now()) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var routes by remember { mutableStateOf(listOf<Route>()) }
    var edit by remember { mutableStateOf<EditRequest?>(null) }
    var calSelected by remember { mutableStateOf(LocalDate.now()) }
    var pageKey by remember { mutableStateOf("colors") }
    var pageVisible by remember { mutableStateOf(false) }
    val app = appColors(settings)
    val notes by vm.notes.collectAsStateWithLifecycle()
    val noteFolders by vm.noteFolders.collectAsStateWithLifecycle()
    var homeNotes by rememberSaveable { mutableStateOf(false) }   // 홈: false = 매트릭스, true = 전체 메모
    var noteFolder by rememberSaveable { mutableLongStateOf(0L) }   // 메모 탭에서 열어 둔 폴더
    var noteDraft by remember { mutableStateOf<NoteDraft?>(null) }

    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val screens = rememberSaveableStateHolder()

    // 완료하면 잠깐 "되돌리기"를 보여줍니다.
    val toggle: (Task, LocalDate) -> Unit = { task, d ->
        val wasDone = data.isDone(task, d)
        vm.toggle(task, d)
        snackbar.currentSnackbarData?.dismiss()
        if (!wasDone) scope.launch {
            val r = snackbar.showSnackbar("'${task.title.take(14)}' 완료!", "되돌리기", duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed && vm.data.value.isDone(task, d)) vm.toggle(task, d)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            today = LocalDate.now()
        }
    }
    LaunchedEffect(openTaskId) {
        if (openTaskId != null) {
            pageVisible = false
            routes = listOf(Route.Detail(openTaskId, null))
            onOpenHandled()
        }
    }

    val tabs = listOf(
        R.drawable.ic_nav_home to "홈",
        R.drawable.ic_nav_calendar to "캘린더",
        R.drawable.ic_nav_tag to "태그",
        R.drawable.ic_nav_memo to "메모",
        R.drawable.ic_nav_settings to "설정"
    )
    // 다른 탭에서 뒤로가기를 누르면 앱이 꺼지지 않고 홈으로 갑니다.
    BackHandler(enabled = tab != 0) { tab = 0 }
    // 메모 폴더 안에서는 한 폴더씩 바깥으로
    BackHandler(enabled = tab == 3 && noteFolder != 0L) {
        noteFolder = noteFolders.firstOrNull { it.id == noteFolder }?.parentId ?: 0L
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(
                        containerColor = app.footer
                    ) {
                        tabs.forEachIndexed { i, (icon, label) ->
                            NavigationBarItem(
                                selected = tab == i,
                                onClick = { tab = i },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                icon = { Icon(painterResource(icon), contentDescription = null) },
                                label = { Text(label, fontSize = 12.sp, maxLines = 1) }
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                // 설정 화면에는 추가할 것이 없어서 + 를 숨깁니다.
                if (tab != 4) FloatingActionButton(
                    onClick = {
                        // 메모 화면에서는 + 가 새 메모, 나머지 화면에서는 새 할 일
                        // 메모 탭에서 폴더를 열어 뒀으면 그 폴더에 써집니다.
                        if (tab == 3) noteDraft = NoteDraft.new(noteFolders.firstOrNull { it.id == noteFolder }?.id ?: 0L)
                        else if (tab == 0 && homeNotes) noteDraft = NoteDraft.new(0L)
                        else edit = EditRequest(null, 0, if (tab == 1) calSelected else today)
                    },
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) { Text("+", fontSize = 26.sp) }
            }
        ) { pad ->
            // 위쪽 컨테이너: 여백 없이 꽉 채운 반투명 흰 배경
            Box(
                Modifier
                    .padding(pad)
                    .fillMaxSize()
                    .background(app.window)
            ) {
                Crossfade(targetState = tab, label = "tab") { t ->
                    // 탭을 옮겨 다녀도 검색어 · 필터 · 스크롤이 그대로 남습니다.
                    screens.SaveableStateProvider(t) {
                    when (t) {
                        0 -> Column(Modifier.fillMaxSize()) {
                            HomeSwitch(homeNotes) { homeNotes = it }
                            Crossfade(targetState = homeNotes, modifier = Modifier.weight(1f), label = "home") { memo ->
                                if (memo) AllNotesScreen(notes, noteFolders) { noteDraft = NoteDraft.of(it) }
                                else MatrixScreen(data, today, onQuadrant = { routes = listOf(Route.Quadrant(it)) })
                            }
                        }
                        1 -> CalendarScreen(
                            data, today, calSelected,
                            onSelect = { calSelected = it },
                            onTask = { task, d -> routes = listOf(Route.Detail(task.id, d)) },
                            onToggle = toggle
                        )
                        2 -> TagScreen(
                            data, today,
                            onOpen = { task, d -> routes = listOf(Route.Detail(task.id, d)) },
                            onToggle = toggle,
                            onReorder = { vm.reorder(it) }
                        )
                        3 -> NoteFoldersScreen(
                            vm, notes, noteFolders, today,
                            current = noteFolder,
                            onMove = { noteFolder = it },
                            onOpen = { noteDraft = NoteDraft.of(it) }
                        )
                        else -> SettingsScreen(
                            vm, settings,
                            onColors = { pageKey = "colors"; pageVisible = true },
                            onCategories = { pageKey = "categories"; pageVisible = true },
                            onNotif = { pageKey = "notif"; pageVisible = true }
                        )
                    }
                    }
                }
            }
        }

        // 설정의 색상/카테고리/알림은 새 화면으로 열립니다.
        AnimatedVisibility(
            visible = pageVisible,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it })
        ) {
            BackHandler { pageVisible = false }
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column(Modifier.fillMaxSize()) {
                    TextButton(
                        onClick = { pageVisible = false },
                        modifier = Modifier.padding(start = 8.dp, top = 8.dp)
                    ) { Text("‹ 뒤로") }
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(app.window)
                            .verticalScroll(rememberScrollState())
                            .padding(18.dp)
                            .padding(bottom = 24.dp)
                    ) {
                        when (pageKey) {
                            "colors" -> ColorSettingsSheet(vm, settings)
                            "categories" -> CategorySettingsSheet(vm, data)
                            else -> NotifSheet(
                                settings,
                                onChange = { f -> vm.updateSettings(true, f) },
                                onRequestPerm = onRequestPerm
                            )
                        }
                    }
                }
            }
        }

        // 할 일 목록 · 상세: 바깥을 누르거나 끌어내리면 닫히고, 뒤로가기는 한 단계씩
        val lastRoute = remember { arrayOfNulls<Route>(1) }
        if (routes.isNotEmpty()) lastRoute[0] = routes.last()
        AppSheet(
            visible = routes.isNotEmpty(),
            dismissible = true,
            onDismiss = { routes = emptyList() },
            onBack = { routes = routes.dropLast(1) }
        ) {
            Crossfade(targetState = lastRoute[0], label = "sheet") { r ->
                when (r) {
                    is Route.Quadrant -> QuadrantSheet(
                        r.p, data, today,
                        onOpen = { routes = routes + Route.Detail(it.id, null) },
                        onToggle = { toggle(it, today) },
                        onAdd = { edit = EditRequest(null, r.p, today) }
                    )
                    is Route.Detail -> {
                        val t = data.tasks.firstOrNull { it.id == r.taskId }
                        if (t != null) {
                            DetailSheet(
                                t, r.date, data, today,
                                onBack = if (routes.size > 1) ({ routes = routes.dropLast(1) }) else null,
                                onToggleTask = { toggle(t, r.date ?: today) },
                                onToggleSub = { vm.toggleSub(it) },
                                onEdit = { edit = EditRequest(t.id) }
                            )
                        } else if (data !== Data.EMPTY) {
                            LaunchedEffect(r) { routes = routes.filterNot { it == r } }
                        }
                    }
                    null -> {}
                }
            }
        }

        // 할 일 쓰기 · 수정: 아래에서 올라오는 창이 아니라 화면 전체를 쓰는 새 화면
        val lastEdit = remember { arrayOfNulls<EditRequest>(1) }
        edit?.let { lastEdit[0] = it }
        AppPage(visible = edit != null, onBack = { edit = null }) {
            lastEdit[0]?.let { e ->
                key(e) {
                    EditSheet(
                        existing = e.taskId?.let { id -> data.tasks.firstOrNull { it.id == id } },
                        defaultPriority = e.priority,
                        defaultDate = e.date,
                        data = data,
                        today = today,
                        settings = settings,
                        onSettings = { f -> vm.updateSettings(true, f) },
                        onSave = { task, prev, memos, subs -> vm.saveTask(task, prev, memos, subs) },
                        onDelete = { id ->
                            vm.deleteTask(id)
                            routes = routes.filterNot { it is Route.Detail && it.taskId == id }
                            edit = null
                        },
                        onCancel = { edit = null },
                        onDone = { edit = null }
                    )
                }
            }
        }

        // 메모 쓰기: 어떻게 닫아도 자동으로 저장됩니다.
        val lastDraft = remember { arrayOfNulls<NoteDraft>(1) }
        noteDraft?.let { lastDraft[0] = it }
        val closeNote: () -> Unit = {
            noteDraft?.save(vm)
            noteDraft = null
        }
        AppSheet(visible = noteDraft != null, dismissible = true, onDismiss = closeNote) {
            lastDraft[0]?.let { nd ->
                key(nd) {
                    NoteEditor(
                        nd, noteFolders,
                        onAutoSave = { nd.save(vm) },
                        onDelete = { nd.delete(vm); noteDraft = null },
                        onDone = closeNote
                    )
                }
            }
        }

        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 84.dp))
    }
}
