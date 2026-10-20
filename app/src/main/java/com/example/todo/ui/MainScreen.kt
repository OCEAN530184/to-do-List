package com.example.todo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.todo.domain.Data
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

sealed interface Route {
    data class Quadrant(val p: Int) : Route
    data class Day(val date: LocalDate) : Route
    data class Detail(val taskId: Long, val date: LocalDate?) : Route
}

/** 할 일 추가/수정 창을 열어 달라는 요청 */
data class EditRequest(val taskId: Long?, val priority: Int = 0, val date: LocalDate? = null)

@OptIn(ExperimentalMaterial3Api::class)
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

    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            today = LocalDate.now()
        }
    }
    LaunchedEffect(openTaskId) {
        if (openTaskId != null) {
            routes = listOf(Route.Detail(openTaskId, null))
            onOpenHandled()
        }
    }

    val tabs = listOf("⌂" to "홈", "▤" to "캘린더", "#" to "태그", "⚙" to "설정")

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar(containerColor = app.footer) {
                    tabs.forEachIndexed { i, (icon, label) ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            icon = { Text(icon, fontSize = 18.sp) },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { edit = EditRequest(null, 0, if (tab == 1) calSelected else today) },
                    shape = RoundedCornerShape(16.dp),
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
                    when (t) {
                        0 -> MatrixScreen(data, today, onQuadrant = { routes = listOf(Route.Quadrant(it)) })
                        1 -> CalendarScreen(
                            data, today, calSelected,
                            onSelect = { calSelected = it },
                            onTask = { task, d -> routes = listOf(Route.Detail(task.id, d)) },
                            onToggle = { task, d -> vm.toggle(task, d) }
                        )
                        2 -> TagScreen(
                            data, today,
                            onOpen = { task, d -> routes = listOf(Route.Detail(task.id, d)) },
                            onToggle = { task, d -> vm.toggle(task, d) },
                            onReorder = { vm.reorder(it) }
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
                            .imePadding()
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
    }

    if (routes.isNotEmpty()) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
        ModalBottomSheet(
            onDismissRequest = { routes = emptyList() },
            sheetState = sheetState,
            containerColor = app.windowSolid
        ) {
            Column(Modifier.fillMaxWidth()) {
                if (routes.size > 1) {
                    TextButton(
                        onClick = { routes = routes.dropLast(1) },
                        modifier = Modifier.padding(start = 8.dp)
                    ) { Text("‹ 뒤로") }
                }
                Crossfade(targetState = routes.last(), label = "sheet") { r ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp)
                            .padding(bottom = 32.dp)
                    ) {
                        when (r) {
                            is Route.Quadrant -> QuadrantSheet(
                                r.p, data, today,
                                onOpen = { routes = routes + Route.Detail(it.id, null) },
                                onToggle = { vm.toggle(it, today) },
                                onAdd = { edit = EditRequest(null, r.p, today) }
                            )
                            is Route.Day -> DaySheet(
                                r.date, data, today,
                                onOpen = { routes = routes + Route.Detail(it.id, r.date) },
                                onToggle = { vm.toggle(it, r.date) },
                                onAdd = { edit = EditRequest(null, 0, r.date) }
                            )
                            is Route.Detail -> {
                                val t = data.tasks.firstOrNull { it.id == r.taskId }
                                if (t != null) {
                                    DetailSheet(
                                        t, r.date, data, today,
                                        onToggleTask = { vm.toggle(t, r.date ?: today) },
                                        onToggleSub = { vm.toggleSub(it) },
                                        onEdit = { edit = EditRequest(t.id) }
                                    )
                                } else if (data !== Data.EMPTY) {
                                    LaunchedEffect(r) { routes = routes.dropLast(1) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 할 일 추가/수정 창: 뒤로가기 버튼으로만 닫히고, 끌어서 닫을 수 없습니다.
    val e = edit
    if (e != null) {
        FormSheetDialog(onClose = { edit = null }) { close ->
            EditSheet(
                existing = e.taskId?.let { id -> data.tasks.firstOrNull { it.id == id } },
                defaultPriority = e.priority,
                defaultDate = e.date,
                data = data,
                today = today,
                onSave = { task, prev, memos, subs -> vm.saveTask(task, prev, memos, subs) },
                onDelete = { id ->
                    vm.deleteTask(id)
                    routes = routes.filterNot { it is Route.Detail && it.taskId == id }
                    close()
                },
                onCancel = close,
                onDone = close
            )
        }
    }
}

/**
 * 아래에서 올라오는 입력 창. 올라오고 내려가는 애니메이션은 있지만
 * 끌어서 닫기와 바깥 터치로 닫기는 없고, 기기의 뒤로가기로만 닫힙니다.
 */
@Composable
private fun FormSheetDialog(onClose: () -> Unit, content: @Composable (close: () -> Unit) -> Unit) {
    var visible by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { visible = true }
    val close: () -> Unit = {
        if (visible) {
            visible = false
            scope.launch {
                delay(300)
                onClose()
            }
        }
    }
    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it })
            ) {
                Surface(
                    Modifier.fillMaxWidth().fillMaxHeight(0.93f),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .imePadding()
                            .padding(horizontal = 18.dp)
                            .padding(top = 18.dp, bottom = 28.dp)
                    ) { content(close) }
                }
            }
        }
    }
}
