package com.example.todo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.todo.data.Note
import com.example.todo.data.NoteFolder
import com.example.todo.domain.shortDate
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private const val NO_FOLDER_COLOR = 0xFFC4C4C4L

/** 쓰고 있는 메모. 닫거나 앱을 벗어날 때 save 로 저장합니다. */
class NoteDraft private constructor(private val origin: Note, val isNew: Boolean) {
    var title by mutableStateOf(origin.title)
    var body by mutableStateOf(origin.body)
    var folderId by mutableLongStateOf(origin.folderId)
    private var last = origin
    private var deleted = false

    /** 내용이 비었거나 바뀐 게 없으면 저장하지 않습니다. */
    fun save(vm: TodoViewModel) {
        if (deleted || (title.isBlank() && body.isBlank())) return
        if (title == last.title && body == last.body && folderId == last.folderId) return
        last = origin.copy(title = title.trim(), body = body, folderId = folderId, updatedAt = System.currentTimeMillis())
        vm.saveNote(last)
    }

    fun delete(vm: TodoViewModel) {
        deleted = true
        vm.deleteNote(origin.id)
    }

    companion object {
        fun of(n: Note) = NoteDraft(n, false)

        // 새 메모의 번호는 만든 시각으로 미리 정해서, 자동 저장이 여러 번 되어도 하나만 남습니다.
        fun new(folderId: Long): NoteDraft {
            val now = System.currentTimeMillis()
            return NoteDraft(Note(now, folderId, "", "", now, now), true)
        }
    }
}

private fun noteDate(ms: Long): String {
    val d = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()
    return if (d.year == LocalDate.now().year) shortDate(d) else "${d.year}/${shortDate(d)}"
}

/** 홈 위쪽의 매트릭스 ↔ 전체 메모 전환 버튼 */
@Composable
fun HomeSwitch(showNotes: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        listOf(false to "매트릭스", true to "전체 메모").forEach { (v, label) ->
            val on = v == showNotes
            Box(
                Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (on) MaterialTheme.colorScheme.surfaceContainerLowest else Color.Transparent)
                    .clickable { onChange(v) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    fontSize = 14.sp,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun NoteCard(note: Note, folder: NoteFolder?, showFolder: Boolean, bodyLines: Int, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(if (showFolder) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.primaryContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        if (note.title.isNotBlank()) {
            Text(note.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (note.body.isNotBlank()) {
            Text(note.body.trim(), fontSize = 14.sp, lineHeight = 20.sp, maxLines = bodyLines, overflow = TextOverflow.Ellipsis)
        }
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (showFolder) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(Color(folder?.color ?: NO_FOLDER_COLOR)))
                Spacer(Modifier.width(5.dp))
            }
            Text(
                (if (showFolder) (folder?.name ?: "폴더 없음") + " · " else "") + noteDate(note.createdAt),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

/** 홈의 전체 메모: 폴더와 상관없이 쓴 순서대로 쭉 */
@Composable
fun AllNotesScreen(notes: List<Note>, folders: List<NoteFolder>, onOpen: (Note) -> Unit) {
    var oldFirst by rememberSaveable { mutableStateOf(false) }
    val list = if (oldFirst) notes.asReversed() else notes
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).padding(top = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("전체 메모", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = { oldFirst = !oldFirst }) { Text(if (oldFirst) "오래된순" else "최신순") }
        }
        if (list.isEmpty()) EmptyText("새 메모를 쓰려면 + 를 누르세요")
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(top = 4.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(list, key = { it.id }) { n ->
                NoteCard(n, folders.firstOrNull { it.id == n.folderId }, true, 8) { onOpen(n) }
            }
        }
    }
}

/** 맨 바깥부터 이 폴더까지의 길. 잘못된 자료로 고리가 생겨도 멈춥니다. */
fun folderPath(id: Long, folders: List<NoteFolder>): List<NoteFolder> {
    val out = ArrayList<NoteFolder>()
    var cur = folders.firstOrNull { it.id == id }
    while (cur != null && out.none { it.id == cur?.id }) {
        out.add(0, cur)
        val up = cur.parentId
        cur = folders.firstOrNull { it.id == up }
    }
    return out
}

private fun pathName(id: Long, folders: List<NoteFolder>): String =
    folderPath(id, folders).joinToString(" › ") { it.name }

private fun dateGroup(ms: Long, today: LocalDate): String {
    val d = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()
    return when {
        d == today -> "오늘"
        d.year == today.year && d.month == today.month -> "이번 달"
        d.year == today.year -> "${d.monthValue}월"
        else -> "${d.year}년 ${d.monthValue}월"
    }
}

/** 메모 탭: 네모난 폴더가 먼저, 그 아래에 이 자리에 있는 메모가 네모나게 보입니다. */
@Composable
fun NoteFoldersScreen(
    vm: TodoViewModel,
    notes: List<Note>,
    folders: List<NoteFolder>,
    today: LocalDate,
    current: Long,
    onMove: (folderId: Long) -> Unit,
    onOpen: (Note) -> Unit
) {
    var editing by remember { mutableStateOf<NoteFolder?>(null) }
    var creating by remember { mutableStateOf(false) }
    val path = folderPath(current, folders)
    val here = path.lastOrNull()
    val hereId = here?.id ?: 0L
    val inFolders = folders.filter { it.parentId == hereId }
    val inNotes = notes.filter { it.folderId == hereId }
    val groups = inNotes.groupBy { dateGroup(it.createdAt, today) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).padding(top = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                here?.name ?: "메모",
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (here != null) TextButton(onClick = { editing = here }) { Text("폴더 편집") }
            TextButton(onClick = { creating = true }) { Text("+ 폴더") }
        }
        // 폴더 안에서는 지금 위치를 보여주고, 누르면 그 폴더로 갑니다.
        if (here != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { onMove(0L) }) { Text("메모", color = MaterialTheme.colorScheme.onSurface) }
                path.forEach { f ->
                    Text("›", fontSize = 16.sp, color = MaterialTheme.colorScheme.outline)
                    TextButton(onClick = { onMove(f.id) }) {
                        Text(
                            f.name,
                            fontWeight = if (f.id == hereId) FontWeight.Bold else FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
        if (inFolders.isEmpty() && inNotes.isEmpty()) EmptyText("비어 있어요. + 를 눌러 메모를 써 보세요")
        key(hereId) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(100.dp),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(top = 4.dp, bottom = 88.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(inFolders, key = { "f${it.id}" }) { f ->
                    val count = notes.count { it.folderId == f.id } + folders.count { it.parentId == f.id }
                    FolderTile(f, count, onClick = { onMove(f.id) }, onLongClick = { editing = f })
                }
                groups.forEach { (label, list) ->
                    item(key = "g$label", span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            label,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(start = 4.dp, top = 10.dp)
                        )
                    }
                    items(list, key = { "n${it.id}" }) { n -> NoteTile(n) { onOpen(n) } }
                }
            }
        }
    }

    if (creating) {
        FolderDialog(null, hereId, folders, onDismiss = { creating = false }, onDelete = {}) { name, color, parent ->
            vm.addNoteFolder(name, color, parent)
            creating = false
        }
    }
    val target = editing
    if (target != null) {
        FolderDialog(
            target, target.parentId, folders,
            onDismiss = { editing = null },
            onDelete = {
                if (target.id == hereId) onMove(target.parentId)
                vm.deleteNoteFolder(target)
                editing = null
            }
        ) { name, color, parent ->
            vm.updateNoteFolder(target.copy(name = name, color = color, parentId = parent))
            editing = null
        }
    }
}

/** 종이가 꽂힌 네모 폴더. 누르면 들어가고, 길게 누르면 편집합니다. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderTile(folder: NoteFolder, count: Int, onClick: () -> Unit, onLongClick: () -> Unit) {
    val color = Color(folder.color)
    val pocket = lerp(color, Color.White, 0.72f)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(20.dp))
            .background(color)
            .combinedClickable(onClick = onClick, onLongClickLabel = "폴더 편집", onLongClick = onLongClick)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val r = CornerRadius(w * 0.04f, w * 0.04f)
            // 메모가 있으면 종이 한 장, 여러 개면 두 장
            if (count > 1) drawRoundRect(Color.White.copy(alpha = 0.6f), Offset(w * 0.3f, h * 0.17f), Size(w * 0.52f, h * 0.5f), r)
            if (count > 0) drawRoundRect(Color.White, Offset(w * 0.2f, h * 0.11f), Size(w * 0.54f, h * 0.5f), r)
            val front = Path().apply {
                moveTo(0f, h * 0.24f)
                lineTo(w * 0.4f, h * 0.24f)
                cubicTo(w * 0.52f, h * 0.24f, w * 0.5f, h * 0.34f, w * 0.63f, h * 0.34f)
                lineTo(w, h * 0.34f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(front, pocket)
        }
        Column(Modifier.fillMaxSize().padding(start = 11.dp, end = 9.dp, bottom = 9.dp)) {
            Spacer(Modifier.weight(0.4f))
            Row(Modifier.fillMaxWidth().weight(0.6f), verticalAlignment = Alignment.Top) {
                Text("$count", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.weight(1f))
                Tomato(tomatoFor(folder.color), size = 20.dp)
            }
            Text(
                folder.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** 네모난 메모. 안에는 내용, 아래에는 제목과 날짜 */
@Composable
private fun NoteTile(note: Note, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .padding(11.dp)
        ) {
            Text(
                note.body.trim().ifEmpty { note.title },
                fontSize = 12.sp,
                lineHeight = 17.sp,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (note.title.isNotBlank()) {
            Text(
                note.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp)
            )
        }
        Text(
            noteDate(note.createdAt),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = 2.dp, bottom = 6.dp)
        )
    }
}

/** 폴더 만들기 / 이름·색·위치 바꾸기 / 삭제 */
@Composable
private fun FolderDialog(
    folder: NoteFolder?,
    startParent: Long,
    folders: List<NoteFolder>,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: (name: String, color: Long, parentId: Long) -> Unit
) {
    var parent by remember { mutableLongStateOf(startParent) }
    // 자기 자신이나 자기 안에 있는 폴더 속으로는 옮길 수 없습니다.
    val places = folders.filter { f -> folder == null || folderPath(f.id, folders).none { it.id == folder.id } }
    var name by remember { mutableStateOf(folder?.name ?: "") }
    var color by remember { mutableLongStateOf(folder?.color ?: PALETTE[0]) }
    var pick by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    if (pick) {
        CategoryColorDialog(color, onDismiss = { pick = false }) { c ->
            color = c
            pick = false
        }
    } else if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("폴더를 삭제할까요?") },
            text = { Text("안에 있는 메모와 폴더는 지워지지 않고 한 칸 바깥으로 옮겨져요.") },
            dismissButton = { CancelButton(onClick = { confirmDelete = false }) },
            confirmButton = { AppButton(onClick = onDelete) { Text("삭제") } }
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(if (folder == null) "새 폴더" else "폴더 편집") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(44.dp).clip(CircleShape).background(Color(color)).clickable { pick = true })
                        AppField(
                            value = name,
                            onValueChange = { name = it.replace("\n", "") },
                            placeholder = { Text("폴더 이름") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (places.isNotEmpty()) {
                        SectionLabel("어디에 둘까요?")
                        ChipRow {
                            AppChip("맨 바깥", parent == 0L) { parent = 0L }
                            places.forEach { f -> AppChip(pathName(f.id, folders), parent == f.id) { parent = f.id } }
                        }
                    }
                    if (folder != null) {
                        TextButton(onClick = { confirmDelete = true }) { Text("폴더 삭제", color = RED) }
                    }
                }
            },
            dismissButton = { CancelButton(onClick = onDismiss) },
            confirmButton = {
                AppButton(
                    enabled = name.isNotBlank(),
                    onClick = { onSave(name.trim(), color, parent) }
                ) { Text("저장") }
            }
        )
    }
}

/** 메모 쓰기/고치기. 저장 버튼 없이 닫을 때 저장됩니다. */
@Composable
fun NoteEditor(
    draft: NoteDraft,
    folders: List<NoteFolder>,
    onAutoSave: () -> Unit,
    onDelete: () -> Unit,
    onDone: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }
    // 쓰는 도중 다른 앱으로 나가도 내용이 남도록 저장해 둡니다.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { onAutoSave() }

    val bodyFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (draft.isNew) {
            delay(350)
            bodyFocus.requestFocus()
        }
    }

    SheetBody(
        fill = true,
        scroll = false,
        header = {
            Text(
                if (draft.isNew) "새 메모" else "메모",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
            if (!draft.isNew) TextButton(onClick = { confirmDelete = true }) { Text("삭제", color = RED) }
            AppButton(onClick = onDone) { Text("완료") }
        }
    ) {
        ChipRow(wrap = false) {
            AppChip("폴더 없음", draft.folderId == 0L) { draft.folderId = 0L }
            folders.forEach { f -> AppChip(pathName(f.id, folders), draft.folderId == f.id, dotColor = f.color) { draft.folderId = f.id } }
        }
        Spacer(Modifier.height(4.dp))
        AppField(
            value = draft.title,
            onValueChange = { draft.title = it.replace("\n", "") },
            placeholder = { Text("제목 (없어도 돼요)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        // 남은 공간을 다 쓰고, 길어지면 글칸 안에서 스크롤됩니다.
        AppField(
            value = draft.body,
            onValueChange = { draft.body = it },
            placeholder = { Text("메모를 써 보세요") },
            modifier = Modifier.fillMaxWidth().weight(1f).focusRequester(bodyFocus)
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("메모를 삭제할까요?") },
            text = { Text("삭제한 메모는 되돌릴 수 없어요.") },
            dismissButton = { CancelButton(onClick = { confirmDelete = false }) },
            confirmButton = {
                AppButton(
                    onClick = { confirmDelete = false; onDelete() }
                ) { Text("삭제") }
            }
        )
    }
}
