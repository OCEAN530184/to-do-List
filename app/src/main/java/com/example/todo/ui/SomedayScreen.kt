package com.example.todo.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.todo.R
import com.example.todo.data.Category
import com.example.todo.data.Task
import com.example.todo.domain.Data
import java.time.LocalDate

/** 날짜 없는 할 일 */
fun somedayTasks(data: Data): List<Task> = data.tasks.filter { it.unit == "NONE" }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SomedayScreen(
    data: Data,
    today: LocalDate,
    onToggle: (Task) -> Unit,
    onOpen: (Task) -> Unit,
    onReorder: (List<Task>) -> Unit,
    onCategory: (Category) -> Unit,
    onAddCategory: () -> Unit,
    onSearch: () -> Unit
) {
    val all = somedayTasks(data)
    val open = all.filter { !data.isDone(it, today) }
    val done = all.filter { data.isDone(it, today) }
    var showDone by rememberSaveable { mutableStateOf(false) }
    val catIds = data.cats.map { it.id }.toSet()

    Column(Modifier.fillMaxSize()) {
        BigHeader("언젠가", "날짜 없는 할 일 ${open.size}") {
            IconBtn(R.drawable.ic_search, "검색", onClick = onSearch)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 96.dp)) {
            if (data.cats.isEmpty() && open.isEmpty()) {
                Text(
                    "날짜를 정하지 않은 할 일이 여기 모여요.\n아래 + 로 적어 보세요.",
                    fontSize = 14.sp, color = MUTED, lineHeight = 22.sp, modifier = Modifier.padding(vertical = 16.dp)
                )
            }
            data.cats.forEachIndexed { i, c ->
                val list = open.filter { it.categoryId == c.id }
                // 제목을 누르거나 꾹 누르면 이름 바꾸기 · 순서 · 삭제
                Row(
                    Modifier.fillMaxWidth().padding(top = if (i == 0) 12.dp else 18.dp).heightIn(min = 36.dp)
                        .combinedClickable(onClickLabel = "${c.name} 카테고리 메뉴", onClick = { onCategory(c) }, onLongClick = { onCategory(c) }),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(c.name, fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text("${list.size}", fontSize = 12.sp, color = FAINT)
                }
                if (list.isEmpty()) Text("비어 있어요", fontSize = 13.sp, color = FAINT, modifier = Modifier.padding(bottom = 4.dp))
                ReorderList(list, { it.id }, onReorder) { t ->
                    TaskLine(t, today, data, { onToggle(t) }, { onOpen(t) }, showCategory = false, handle = true)
                }
            }
            val none = open.filter { it.categoryId !in catIds }
            if (none.isNotEmpty()) {
                SectionTitle(if (data.cats.isEmpty()) "할 일" else "카테고리 없음", MUTED, top = if (data.cats.isEmpty()) 12.dp else 18.dp)
                ReorderList(none, { it.id }, onReorder) { t ->
                    TaskLine(t, today, data, { onToggle(t) }, { onOpen(t) }, showCategory = false, handle = true)
                }
            }
            Row(Modifier.padding(top = 14.dp)) {
                SmallTextButton("+ 카테고리 추가", MUTED, onAddCategory)
            }
            if (done.isNotEmpty()) {
                SectionTitle("끝낸 일 ${done.size}", MUTED) {
                    SmallTextButton(if (showDone) "접기" else "보기", MUTED) { showDone = !showDone }
                }
                if (showDone) done.forEach { t -> TaskLine(t, today, data, { onToggle(t) }, { onOpen(t) }) }
            }
            if (open.any { it.priority > 0 }) DotLegend()
        }
    }
}
