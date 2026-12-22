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

    // 목록에서 하위 작업을 접어 둔 할 일. 앱을 껐다 켜도 남습니다.
    private val foldPrefs = app.getSharedPreferences("folds", Context.MODE_PRIVATE)
    private val _folded = MutableStateFlow(
        foldPrefs.getStringSet("tasks", emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
    )
    val folded: StateFlow<Set<Long>> = _folded.asStateFlow()

    fun toggleFold(taskId: Long) {
        val s = if (taskId in _folded.value) _folded.value - taskId else _folded.value + taskId
        _folded.value = s
        foldPrefs.edit().putStringSet("tasks", s.map { it.toString() }.toSet()).apply()
    }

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

    fun addCategory(name: String, color: Long) = write { dao.insertCategory(Category(name = name, color = color)) }

    fun updateCategory(cat: Category) = write { dao.updateCategory(cat) }

    fun deleteCategory(cat: Category) = write {
        val rest = dao.getCategories().filter { it.id != cat.id }
        if (rest.isNotEmpty()) {
            dao.moveCategory(cat.id, rest.first().id)
            dao.deleteCategory(cat)
        }
    }

    // 메모장은 알림/위젯과 상관이 없어서 Hooks.refresh 를 부르지 않습니다.
    fun saveNote(note: Note) {
        viewModelScope.launch { dao.putNote(note) }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch { dao.deleteNoteById(id) }
    }

    fun addNoteFolder(name: String, color: Long, parentId: Long) {
        viewModelScope.launch { dao.insertNoteFolder(NoteFolder(name = name, color = color, parentId = parentId)) }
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
