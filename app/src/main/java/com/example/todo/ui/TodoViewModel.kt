package com.example.todo.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.todo.Hooks
import com.example.todo.data.Backup
import com.example.todo.data.Category
import com.example.todo.data.Memo
import com.example.todo.data.Note
import com.example.todo.data.NoteFolder
import com.example.todo.data.Settings
import com.example.todo.data.SettingsStore
import com.example.todo.data.SubDone
import com.example.todo.data.SubTask
import com.example.todo.data.Task
import com.example.todo.data.TodoDatabase
import com.example.todo.data.toggleCompletion
import com.example.todo.domain.Data
import com.example.todo.domain.buildData
import com.example.todo.domain.isRepeat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class TodoViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx: Context = app.applicationContext
    private val db = TodoDatabase.get(app)
    private val dao = db.dao()
    private val store = SettingsStore(app)

    val data: StateFlow<Data> = combine(
        dao.observeTasks(),
        dao.observeCategories(),
        dao.observeMemos(),
        dao.observeSubTasks(),
        dao.observeCompletions()
    ) { t, c, m, s, d -> buildData(t, c, m, s, d) }
        .combine(dao.observeSubDone()) { data, sd -> data.copy(subDone = sd.map { "${it.subId}|${it.dateKey}" }.toSet()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Data.EMPTY)

    /** 메모장: 최근에 쓴 메모가 앞 */
    val notes: StateFlow<List<Note>> = dao.observeNotes()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val noteFolders: StateFlow<List<NoteFolder>> = dao.observeNoteFolders()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _settings = MutableStateFlow(store.load())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.Default) { Hooks.refresh(ctx) }
    }

    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            Hooks.refresh(ctx)
        }
    }

    fun saveTask(task: Task, previous: Task?, memos: List<String>, subs: List<SubTask>) = write {
        val id = if (task.id == 0L) dao.insertTask(task) else {
            dao.updateTask(task)
            task.id
        }
        if (previous != null && (previous.mode != task.mode || previous.unit != task.unit)) {
            dao.deleteCompletionsOf(id)
        }
        dao.deleteMemosOf(id)
        memos.forEachIndexed { i, m -> dao.insertMemo(Memo(taskId = id, text = m, position = i)) }
        // 하위 작업은 번호를 유지한 채 고쳐서, 날짜별 체크 기록이 남게 합니다.
        val keep = subs.map { it.id }.filter { it != 0L }.toSet()
        dao.getSubTasksOf(id).filter { it.id !in keep }.forEach { dao.deleteSubTaskById(it.id) }
        subs.forEachIndexed { i, s ->
            val x = s.copy(taskId = id, position = i)
            if (s.id == 0L) dao.insertSubTask(x) else dao.updateSubTask(x)
        }
    }

    fun deleteTask(id: Long) = write { dao.deleteTaskById(id) }

    fun toggle(task: Task, date: LocalDate) = write { toggleCompletion(dao, task, date) }

    fun toggleSub(task: Task, sub: SubTask, date: LocalDate) = write {
        if (data.value.tasks.firstOrNull { it.id == task.id }?.isRepeat() == true) {
            val key = date.toString()
            if ("${sub.id}|$key" in data.value.subDone) dao.removeSubDone(sub.id, key)
            else dao.addSubDone(SubDone(sub.id, key))
        } else dao.updateSubTask(sub.copy(done = !sub.done))
    }

    /** 끌어서 바꾼 순서를 저장합니다. (등록 시각 값을 새 순서대로 다시 나눠 가짐)  */
    fun reorder(newOrder: List<Task>) = write {
        val vals = newOrder.map { it.createdAt }.sortedDescending().toMutableList()
        for (i in 1 until vals.size) if (vals[i] >= vals[i - 1]) vals[i] = vals[i - 1] - 1
        newOrder.forEachIndexed { i, t -> if (t.createdAt != vals[i]) dao.setCreatedAt(t.id, vals[i]) }
    }

    /** 밀린 일 · 언젠가 할 일을 그 날짜로 (반복 할 일은 건드리지 않습니다) */
    fun moveTo(tasks: List<Task>, date: LocalDate) = write {
        tasks.filter { !it.isRepeat() }.forEach { t ->
            if (t.unit == "NONE") dao.updateTask(t.copy(unit = "DAY", mode = "DATE", startDate = date.toString(), endDate = null))
            else dao.moveToDate(t.id, date.toString())
        }
    }

    /** 날짜를 떼어서 언젠가로 */
    fun moveToSomeday(t: Task) = write {
        dao.updateTask(t.copy(unit = "NONE", mode = "DATE", weekdays = 0, dayOfMonth = 0, startDate = null, endDate = null, time = null))
        dao.deleteCompletionsOf(t.id)
    }

    fun addCategory(name: String, onAdded: (Long) -> Unit = {}) = write {
        val pos = (dao.getCategories().maxOfOrNull { it.position } ?: -1) + 1
        val id = dao.insertCategory(Category(name = name, color = 0, position = pos))
        onAdded(id)
    }

    fun renameCategory(cat: Category, name: String) = write { dao.updateCategory(cat.copy(name = name)) }

    /** 카테고리만 지우고, 그 안의 할 일은 "카테고리 없음"으로 옮깁니다. */
    fun deleteCategory(cat: Category) = write {
        dao.moveCategory(cat.id, 0L)
        dao.deleteCategory(cat)
    }

    fun reorderCategories(list: List<Category>) = write {
        list.forEachIndexed { i, c -> if (c.position != i) dao.setCategoryPosition(c.id, i) }
    }

    fun reorderFolders(list: List<NoteFolder>) {
        viewModelScope.launch { list.forEachIndexed { i, f -> if (f.position != i) dao.setFolderPosition(f.id, i) } }
    }

    /** 메모 목록 · 메모 화면에서 체크 항목을 바로 누를 때 */
    fun toggleNoteCheck(note: Note, line: Int) {
        val body = Checklist.toggle(note.body, line)
        if (body != note.body) saveNote(note.copy(body = body, updatedAt = System.currentTimeMillis()))
    }

    // 메모장은 알림/위젯과 상관이 없어서 Hooks.refresh 를 부르지 않습니다.
    fun saveNote(note: Note) {
        viewModelScope.launch { dao.putNote(note) }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch { dao.deleteNoteById(id) }
    }

    fun addNoteFolder(name: String, parentId: Long) {
        viewModelScope.launch {
            val pos = (dao.getNoteFolders().filter { it.parentId == parentId }.maxOfOrNull { it.position } ?: -1) + 1
            dao.insertNoteFolder(NoteFolder(name = name, color = 0, parentId = parentId, position = pos))
        }
    }

    fun updateNoteFolder(folder: NoteFolder) {
        viewModelScope.launch { dao.updateNoteFolder(folder) }
    }

    /** 폴더만 지우고, 안에 있던 메모와 폴더는 한 칸 바깥으로 옮깁니다. */
    fun deleteNoteFolder(folder: NoteFolder) {
        viewModelScope.launch {
            dao.moveNotes(folder.id, folder.parentId)
            dao.moveNoteFolders(folder.id, folder.parentId)
            dao.deleteNoteFolder(folder)
        }
    }

    fun updateSettings(refresh: Boolean = true, f: (Settings) -> Settings) {
        val s = f(_settings.value)
        _settings.value = s
        store.save(s)
        if (refresh) viewModelScope.launch { Hooks.refresh(ctx) }
    }

    suspend fun exportJson(): String = Backup.export(db, _settings.value)

    suspend fun importJson(text: String): Boolean = try {
        val s = Backup.import(db, text)
        store.save(s)
        _settings.value = s
        Hooks.refresh(ctx)
        true
    } catch (e: Exception) {
        false
    }
}
