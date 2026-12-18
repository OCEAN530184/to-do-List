package com.example.todo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Color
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
                (if (showFolder) (folder?.name ?: "미분류") + " · " else "") + noteDate(note.createdAt),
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

/** 메모 탭: 폴더별 정리. 폴더 이름을 누르면 접고 펼칩니다. */
@Composable
fun NoteFoldersScreen(
    vm: TodoViewModel,
    notes: List<Note>,
    folders: List<NoteFolder>,
    onOpen: (Note) -> Unit,
    onAdd: (folderId: Long) -> Unit
) {
    var closed by rememberSaveable { mutableStateOf(setOf<Long>()) }
    var editing by remember { mutableStateOf<NoteFolder?>(null) }
    var creating by remember { mutableStateOf(false) }
    val byFolder = notes.groupBy { it.folderId }
    // 미분류는 들어 있는 메모가 있을 때만 맨 뒤에 보입니다.
    val groups: List<NoteFolder> = folders +
        (if (byFolder[0L] != null) listOf(NoteFolder(0L, "미분류", NO_FOLDER_COLOR)) else emptyList())

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).padding(top = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("메모", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = { creating = true }) { Text("+ 폴더") }
        }
        if (groups.isEmpty()) EmptyText("폴더를 만들거나 + 를 눌러 메모를 써 보세요")
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(groups, key = { it.id }) { f ->
                val inside = byFolder[f.id].orEmpty()
                val open = f.id !in closed
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { closed = if (open) closed + f.id else closed - f.id },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Spacer(Modifier.width(8.dp))
                        Tomato(Color(f.color), size = 26.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${f.name}  ${inside.size}",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(vertical = 12.dp)
                        )
                        if (f.id != 0L) TextButton(onClick = { editing = f }) { Text("편집") }
                        TextButton(onClick = { onAdd(f.id) }) { Text("+ 메모") }
                        Text(if (open) "▾" else "▸", fontSize = 16.sp, color = MaterialTheme.colorScheme.outline)
                        Spacer(Modifier.width(8.dp))
                    }
                    if (open) inside.forEach { n -> NoteCard(n, f, false, 3) { onOpen(n) } }
                }
            }
        }
    }

    if (creating) {
        FolderDialog(null, onDismiss = { creating = false }, onDelete = {}) { name, color ->
            vm.addNoteFolder(name, color)
            creating = false
        }
    }
    val target = editing
    if (target != null) {
        FolderDialog(
            target,
            onDismiss = { editing = null },
            onDelete = { vm.deleteNoteFolder(target); editing = null }
        ) { name, color ->
            vm.updateNoteFolder(target.copy(name = name, color = color))
            editing = null
        }
    }
}

/** 폴더 만들기 / 이름·색 바꾸기 / 삭제 */
@Composable
private fun FolderDialog(folder: NoteFolder?, onDismiss: () -> Unit, onDelete: () -> Unit, onSave: (String, Long) -> Unit) {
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
            text = { Text("안에 있는 메모는 지워지지 않고 미분류로 옮겨져요.") },
            dismissButton = { CancelButton(onClick = { confirmDelete = false }) },
            confirmButton = { Button(onClick = onDelete, shape = RoundedCornerShape(20.dp)) { Text("삭제") } }
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(if (folder == null) "새 폴더" else "폴더 편집") },
            text = {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(Color(color)).clickable { pick = true })
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it.replace("\n", "") },
                            placeholder = { Text("폴더 이름") },
                            singleLine = true,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (folder != null) {
                        TextButton(onClick = { confirmDelete = true }) { Text("폴더 삭제", color = RED) }
                    }
                }
            },
            dismissButton = { CancelButton(onClick = onDismiss) },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = { onSave(name.trim(), color) },
                    shape = RoundedCornerShape(20.dp)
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
            Button(onClick = onDone) { Text("완료") }
        }
    ) {
        ChipRow(wrap = false) {
            AppChip("미분류", draft.folderId == 0L) { draft.folderId = 0L }
            folders.forEach { f -> AppChip(f.name, draft.folderId == f.id, dotColor = f.color) { draft.folderId = f.id } }
        }
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = draft.title,
            onValueChange = { draft.title = it.replace("\n", "") },
            placeholder = { Text("제목 (없어도 돼요)") },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        // 남은 공간을 다 쓰고, 길어지면 글칸 안에서 스크롤됩니다.
        OutlinedTextField(
            value = draft.body,
            onValueChange = { draft.body = it },
            placeholder = { Text("메모를 써 보세요") },
            shape = RoundedCornerShape(20.dp),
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
                Button(
                    onClick = { confirmDelete = false; onDelete() },
                    shape = RoundedCornerShape(20.dp)
                ) { Text("삭제") }
            }
        )
    }
}
