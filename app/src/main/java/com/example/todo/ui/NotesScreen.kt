package com.example.todo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.todo.R
import com.example.todo.data.Note
import com.example.todo.data.NoteFolder
import com.example.todo.domain.dayName
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private fun dateOf(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()

/** 목록에 쓰는 짧은 날짜: 오늘 / 어제 / 12/20 / 2025.12.20 */
fun shortNoteDate(ms: Long, today: LocalDate): String {
    val d = dateOf(ms)
    return when {
        d == today -> "오늘"
        d == today.minusDays(1) -> "어제"
        d.year == today.year -> "${d.monthValue}/${d.dayOfMonth}"
        else -> "${d.year}.${d.monthValue}.${d.dayOfMonth}"
    }
}

fun longNoteDate(ms: Long): String {
    val d = dateOf(ms)
    return "${d.year}년 ${d.monthValue}월 ${d.dayOfMonth}일 ${dayName(d)}요일"
}

/** 바깥 폴더부터 이 폴더까지 */
fun folderPath(id: Long, folders: List<NoteFolder>): List<NoteFolder> {
    val out = ArrayList<NoteFolder>()
    var cur = folders.firstOrNull { it.id == id }
    var guard = 0
    while (cur != null && guard++ < 20) {
        out.add(0, cur)
        val p = cur.parentId
        cur = folders.firstOrNull { it.id == p && p != cur?.id }
    }
    return out
}

fun pathName(id: Long, folders: List<NoteFolder>): String = folderPath(id, folders).joinToString(" › ") { it.name }

/** 이 폴더와 그 안의 폴더들 */
private fun subtreeIds(id: Long, folders: List<NoteFolder>): Set<Long> {
    val out = mutableSetOf(id)
    var grew = true
    while (grew) {
        val more = folders.filter { it.parentId in out && it.id !in out }.map { it.id }
        grew = more.isNotEmpty()
        out.addAll(more)
    }
    return out
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotesScreen(
    notes: List<Note>,
    folders: List<NoteFolder>,
    current: Long,
    today: LocalDate,
    onFolder: (Long) -> Unit,
    onOpen: (Note) -> Unit,
    onFolderMenu: (NoteFolder) -> Unit,
    onNewFolder: () -> Unit,
    onSearch: () -> Unit,
    onToggleCheck: (Note, Int) -> Unit
) {
    val here = folders.firstOrNull { it.id == current }
    val parent = here?.parentId ?: 0L
    BackHandler(enabled = here != null) { onFolder(parent) }
    val children = folders.filter { it.parentId == (here?.id ?: 0L) }
    val list = (if (here == null) notes else notes.filter { it.folderId == here.id }).sortedByDescending { it.updatedAt }

    Column(Modifier.fillMaxSize()) {
        if (here == null) {
            BigHeader("메모", "폴더 ${folders.size} · 메모 ${notes.size}") {
                IconBtn(R.drawable.ic_search, "검색", onClick = onSearch)
            }
        } else {
            BackHeader(here.name, { onFolder(parent) }) {
                IconBtn(R.drawable.ic_search, "검색", onClick = onSearch)
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(top = 14.dp, bottom = 96.dp)) {
            if (here != null && here.parentId != 0L) {
                Text(pathName(here.id, folders), fontSize = 12.sp, color = MUTED, modifier = Modifier.padding(bottom = 8.dp))
            }
            // 폴더 칸: 세 개씩. 누르면 열고, 꾹 누르면 메뉴
            val tiles = children.map<NoteFolder, NoteFolder?> { it } + listOf(null)
            tiles.chunked(3).forEach { rowItems ->
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowItems.forEach { f ->
                        val shape = RoundedCornerShape(6.dp)
                        if (f != null) {
                            val ids = subtreeIds(f.id, folders)
                            val count = notes.count { it.folderId in ids }
                            Column(
                                Modifier.weight(1f).heightIn(min = 64.dp).clip(shape).border(1.dp, LINE, shape)
                                    .combinedClickable(onClickLabel = "${f.name} 폴더 열기", onClick = { onFolder(f.id) }, onLongClick = { onFolderMenu(f) })
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(f.name, fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${count}개", fontSize = 12.sp, color = MUTED)
                            }
                        } else {
                            Box(
                                Modifier.weight(1f).heightIn(min = 64.dp).clip(shape).border(1.dp, LINE, shape).clickable(onClick = onNewFolder),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    PIcon(R.drawable.ic_folder_plus, size = 18.dp)
                                    Text(" 새 폴더", fontSize = 13.sp, color = MUTED)
                                }
                            }
                        }
                    }
                    repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            SectionTitle(if (here == null) "최근" else "메모", top = 12.dp)
            if (list.isEmpty()) Text(
                if (here == null) "아직 메모가 없어요.\n아래 + 로 적어 보세요." else "이 폴더는 비어 있어요.",
                fontSize = 14.sp, color = MUTED, lineHeight = 22.sp, modifier = Modifier.padding(vertical = 12.dp)
            )
            list.forEach { n ->
                NoteCard(
                    n,
                    place = if (here == null && n.folderId != 0L) folders.firstOrNull { it.id == n.folderId }?.name else null,
                    today = today,
                    onOpen = { onOpen(n) },
                    onToggle = { line -> onToggleCheck(n, line) }
                )
            }
        }
    }
}

/** 메모 한 장: 체크 항목이 있으면 세 개까지 바로 누를 수 있게, 없으면 내용 두 줄 */
@Composable
fun NoteCard(n: Note, place: String?, today: LocalDate, onOpen: () -> Unit, onToggle: (Int) -> Unit) {
    val items = Checklist.items(n.body)
    val text = Checklist.text(n.body)
    Column {
        Column(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    n.title.ifBlank { "제목 없음" }, fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                    color = if (n.title.isBlank()) FAINT else INK, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                )
                val info = listOfNotNull(
                    place,
                    shortNoteDate(n.updatedAt, today),
                    if (items.isNotEmpty()) "${items.count { it.done }}/${items.size}" else null
                ).joinToString(" · ")
                Text(info, fontSize = 12.sp, color = MUTED, maxLines = 1, modifier = Modifier.padding(start = 8.dp, top = 3.dp))
            }
            if (items.isEmpty()) {
                if (text.isNotBlank()) Text(
                    text, fontSize = 14.sp, color = MUTED, lineHeight = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
        if (items.isNotEmpty()) {
            // 앞에서 세 개만. 끝낸 항목은 뒤로 보냅니다.
            val shown = (items.filter { !it.done } + items.filter { it.done }).take(3)
            shown.forEach { it2 -> CheckItem(it2.text, it2.done) { onToggle(it2.line) } }
            if (items.size > 3) Text(
                "+ ${items.size - 3}개 더", fontSize = 13.sp, color = MUTED,
                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(start = 36.dp, bottom = 10.dp, top = 2.dp)
            ) else Spacer(Modifier.size(8.dp))
        }
        Dashed()
    }
}

/** 메모의 체크 항목 한 줄 (누르면 바로 체크) */
@Composable
fun CheckItem(text: String, done: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp).clickable(onClickLabel = if (done) "체크 풀기" else "체크", onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(28.dp), contentAlignment = Alignment.CenterStart) { CheckMark(done, 18.dp) }
        Text(
            text, fontSize = 15.sp, color = if (done) FAINT else INK,
            textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp)
        )
    }
}

private data class CheckDraft(val text: String, val done: Boolean)

/**
 * 메모 열어보기 · 쓰기.
 * 읽는 화면에서는 체크 항목을 바로 누를 수 있고, 제목과 글은 "수정"을 눌러야 고쳐집니다.
 */
@Composable
fun NotePage(
    noteId: Long?,
    newFolder: Long,
    notes: List<Note>,
    folders: List<NoteFolder>,
    vm: TodoViewModel,
    onClose: () -> Unit
) {
    val saved = notes.firstOrNull { it.id == noteId }
    var editing by remember { mutableStateOf(saved == null) }
    var pickFolder by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    // 쓰는 중인 값
    var title by remember { mutableStateOf(saved?.title ?: "") }
    var text by remember { mutableStateOf(saved?.let { Checklist.text(it.body) } ?: "") }
    val checks = remember { mutableStateListOf<CheckDraft>().also { l -> saved?.let { Checklist.items(it.body).forEach { i -> l.add(CheckDraft(i.text, i.done)) } } } }
    var folderId by remember { mutableLongStateOf(saved?.folderId ?: newFolder) }
    var newCheck by remember { mutableStateOf("") }

    fun startEdit(n: Note) {
        title = n.title
        text = Checklist.text(n.body)
        checks.clear()
        Checklist.items(n.body).forEach { checks.add(CheckDraft(it.text, it.done)) }
        folderId = n.folderId
        newCheck = ""
        editing = true
    }

    fun save() {
        val all = checks.map { it.text to it.done } + (if (newCheck.isNotBlank()) listOf(newCheck to false) else emptyList())
        val body = Checklist.build(text, all)
        val now = System.currentTimeMillis()
        if (saved == null && title.isBlank() && body.isBlank()) return
        vm.saveNote(
            saved?.copy(title = title.trim(), body = body, folderId = folderId, updatedAt = now)
                ?: Note(folderId = folderId, title = title.trim(), body = body, createdAt = now, updatedAt = now)
        )
    }

    val leaveEdit: () -> Unit = {
        save()
        if (saved == null) onClose() else editing = false
    }
    BackHandler(enabled = !pickFolder) { if (editing) leaveEdit() else onClose() }

    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (saved == null) {
            delay(300)
            focus.requestFocus()
        }
    }

    FullPage {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 8.dp, end = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(R.drawable.ic_back, "뒤로", INK) { if (editing) leaveEdit() else onClose() }
            val place = if (folderId == 0L) "폴더 없음" else pathName(folderId, folders)
            Text(place, fontSize = 13.sp, color = MUTED, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (!editing && saved != null) PillButton("수정") { startEdit(saved) }
            if (editing && saved != null) SmallTextButton("삭제", ACCENT) { confirmDelete = true }
        }

        if (!editing && saved != null) {
            // 읽기
            val items = Checklist.items(saved.body)
            val body = Checklist.text(saved.body)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 24.dp)) {
                Text(
                    saved.title.ifBlank { "제목 없음" }, fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 25.sp,
                    lineHeight = 33.sp, color = if (saved.title.isBlank()) FAINT else INK, modifier = Modifier.padding(vertical = 8.dp)
                )
                InkRule()
                Text(
                    longNoteDate(saved.updatedAt) + (if (items.isNotEmpty()) " · ${items.count { it.done }}/${items.size} 완료" else ""),
                    fontSize = 12.sp, color = MUTED, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)
                )
                if (items.isNotEmpty()) {
                    SectionTitle("체크", top = 8.dp)
                    items.forEach { i -> CheckItem(i.text, i.done) { vm.toggleNoteCheck(saved, i.line) } }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(28.dp), contentAlignment = Alignment.CenterStart) { PIcon(R.drawable.ic_plus, size = 18.dp) }
                        PlainField(
                            newCheck,
                            { v ->
                                if (v.contains("\n")) {
                                    if (newCheck.isNotBlank()) vm.saveNote(saved.copy(body = saved.body.trimEnd() + "\n" + Checklist.OPEN + newCheck.trim(), updatedAt = System.currentTimeMillis()))
                                    newCheck = ""
                                } else newCheck = v
                            },
                            "항목 추가", Modifier.weight(1f).padding(start = 8.dp, top = 10.dp, bottom = 10.dp), size = 15.sp, singleLine = false
                        )
                        if (newCheck.isNotBlank()) SmallTextButton("추가", INK) {
                            vm.saveNote(saved.copy(body = saved.body.trimEnd() + "\n" + Checklist.OPEN + newCheck.trim(), updatedAt = System.currentTimeMillis()))
                            newCheck = ""
                        }
                    }
                }
                if (body.isNotBlank()) {
                    SectionTitle("내용", top = if (items.isEmpty()) 8.dp else 18.dp)
                    Text(body, fontSize = 15.sp, lineHeight = 25.sp, modifier = Modifier.padding(top = 4.dp))
                }
                if (items.isEmpty() && body.isBlank()) Text("비어 있는 메모예요. 수정을 눌러 적어 보세요.", fontSize = 14.sp, color = MUTED, modifier = Modifier.padding(top = 12.dp))
            }
        } else {
            // 쓰기
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 24.dp)) {
                PlainField(
                    title, { title = it.replace("\n", "") }, "제목",
                    Modifier.focusRequester(focus).padding(vertical = 8.dp), size = 24.sp, family = Serif, bold = true, singleLine = false
                )
                InkRule()
                ValueRow(R.drawable.ic_folder, "폴더", if (folderId == 0L) "폴더 없음" else pathName(folderId, folders)) { pickFolder = true }
                SectionTitle("내용", top = 14.dp)
                PlainField(text, { text = it }, "적고 싶은 내용", Modifier.padding(vertical = 6.dp).heightIn(min = 80.dp), size = 15.sp, singleLine = false)
                Dashed()
                SectionTitle("체크 항목", top = 14.dp)
                checks.forEachIndexed { i, c ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(36.dp).clickable(onClickLabel = "체크") { checks[i] = c.copy(done = !c.done) },
                            contentAlignment = Alignment.CenterStart
                        ) { CheckMark(c.done, 18.dp) }
                        PlainField(c.text, { v -> checks[i] = c.copy(text = v.replace("\n", "")) }, "항목", Modifier.weight(1f), size = 15.sp)
                        IconBtn(R.drawable.ic_close, "${c.text} 지우기", FAINT) { checks.removeAt(i) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp), contentAlignment = Alignment.CenterStart) { PIcon(R.drawable.ic_plus, size = 18.dp) }
                    PlainField(
                        newCheck,
                        { v ->
                            if (v.contains("\n")) {
                                if (newCheck.isNotBlank()) checks.add(CheckDraft(newCheck.trim(), false))
                                newCheck = ""
                            } else newCheck = v
                        },
                        "항목 추가 (장보기 목록처럼)", Modifier.weight(1f).padding(vertical = 10.dp), size = 15.sp, singleLine = false
                    )
                    if (newCheck.isNotBlank()) SmallTextButton("추가", INK) {
                        checks.add(CheckDraft(newCheck.trim(), false))
                        newCheck = ""
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BarButton("취소", Modifier.weight(1f), faint = true) { if (saved == null) onClose() else editing = false }
                BarButton("저장", Modifier.weight(1f), filled = true, onClick = leaveEdit)
            }
        }
    }

    PaperSheet(visible = pickFolder, onDismiss = { pickFolder = false }) {
        SheetTitle("폴더")
        OptionRow("폴더 없음", selected = folderId == 0L) { folderId = 0L; pickFolder = false }
        folders.sortedBy { pathName(it.id, folders) }.forEach { f ->
            OptionRow(pathName(f.id, folders), selected = folderId == f.id) { folderId = f.id; pickFolder = false }
        }
    }
    if (confirmDelete && saved != null) ConfirmDialog("메모를 지울까요?", "'${saved.title.ifBlank { "제목 없음" }}' 메모가 지워져요.", "삭제", { confirmDelete = false }) {
        confirmDelete = false
        vm.deleteNote(saved.id)
        onClose()
    }
}
