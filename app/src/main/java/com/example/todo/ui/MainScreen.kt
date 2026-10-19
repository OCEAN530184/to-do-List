package com.example.todo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.todo.domain.Data
import kotlinx.coroutines.delay
import java.time.LocalDate

sealed interface Route {
    data class Quadrant(val p: Int) : Route
    data class Day(val date: LocalDate) : Route
    data class Detail(val taskId: Long, val date: LocalDate?) : Route
    data class Edit(val taskId: Long?, val priority: Int = 1, val date: LocalDate? = null) : Route
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(vm: TodoViewModel, openTaskId: Long?, onOpenHandled: () -> Unit, onRequestPerm: () -> Unit) {
    val data by vm.data.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var today by remember { mutableStateOf(LocalDate.now()) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var routes by remember { mutableStateOf(listOf<Route>()) }
    var filter by remember { mutableStateOf(MatrixFilter()) }
    var pageKey by remember { mutableStateOf("colors") }
    var pageVisible by remember { mutableStateOf(false) }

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

    val tabs = listOf("⌂" to "홈", "▤" to "캘린더", "☰" to "To-Do", "⚙" to "설정")

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = appColors(settings).footer) {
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
                onClick = { routes = listOf(Route.Edit(null, 0, today)) },
                shape = RoundedCornerShape(16.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) { Text("+", fontSize = 26.sp) }
        }
    ) { pad ->
        Box(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(appColors(settings).window)
        ) {
            Crossfade(targetState = tab, label = "tab") { t ->
                when (t) {
                    0 -> MatrixScreen(
                        data, settings, filter, { filter = it }, today,
                        onQuadrant = { routes = listOf(Route.Quadrant(it)) }
                    )
                    1 -> CalendarScreen(
                        data, today,
                        onDay = { routes = listOf(Route.Day(it)) },
                        onTask = { task, d -> routes = listOf(Route.Detail(task.id, d)) }
                    )
                    2 -> UnitsScreen(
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

    // 설정의 색상/카테고리/알림은 하단 창이 아니라 새 화면으로 열립니다.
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
                        .padding(horizontal = 10.dp)
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(appColors(settings).window)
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
      // 입력/설정 화면은 처음부터 끝까지 펼쳐진 채로 유지합니다.
      val formMode = routes.last().let { it is Route.Edit }
      key(formMode) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = formMode)
        ModalBottomSheet(
            onDismissRequest = { routes = emptyList() },
            sheetState = sheetState,
            containerColor = appColors(settings).windowSolid
        ) {
            Column(Modifier.fillMaxWidth().imePadding()) {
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
                                r.p, data, filter, today,
                                onOpen = { routes = routes + Route.Detail(it.id, null) },
                                onToggle = { vm.toggle(it, today) },
                                onAdd = { routes = routes + Route.Edit(null, r.p, today) }
                            )
                            is Route.Day -> DaySheet(
                                r.date, data, today,
                                onOpen = { routes = routes + Route.Detail(it.id, r.date) },
                                onToggle = { vm.toggle(it, r.date) },
                                onAdd = { routes = routes + Route.Edit(null, 0, r.date) }
                            )
                            is Route.Detail -> {
                                val t = data.tasks.firstOrNull { it.id == r.taskId }
                                if (t != null) {
                                    DetailSheet(
                                        t, r.date, data, today,
                                        onToggleTask = { vm.toggle(t, r.date ?: today) },
                                        onToggleSub = { vm.toggleSub(it) },
                                        onEdit = { routes = routes + Route.Edit(t.id) }
                                    )
                                } else if (data !== Data.EMPTY) {
                                    LaunchedEffect(r) { routes = routes.dropLast(1) }
                                }
                            }
                            is Route.Edit -> EditSheet(
                                existing = r.taskId?.let { id -> data.tasks.firstOrNull { it.id == id } },
                                defaultPriority = r.priority,
                                defaultDate = r.date,
                                data = data,
                                today = today,
                                onSave = { task, prev, memos, subs -> vm.saveTask(task, prev, memos, subs) },
                                onDelete = { id ->
                                    vm.deleteTask(id)
                                    routes = routes.filterNot { it is Route.Edit || (it is Route.Detail && it.taskId == id) }
                                },
                                onCancel = { routes = routes.dropLast(1) },
                                onDone = { routes = routes.dropLast(1) }
                            )
                        }
                    }
                }
            }
        }
      }
    }
}
