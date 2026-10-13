package com.example.todo.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.todo.Hooks
import com.example.todo.data.Backup
import com.example.todo.data.Category
import com.example.todo.data.Memo
import com.example.todo.data.Settings
import com.example.todo.data.SettingsStore
import com.example.todo.data.SubTask
import com.example.todo.data.Task
import com.example.todo.data.TodoDatabase
import com.example.todo.data.toggleCompletion
import com.example.todo.domain.Data
import com.example.todo.domain.buildData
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
        .stateIn(viewModelScope, SharingStarted.Eagerly, Data.EMPTY)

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

    fun saveTask(task: Task, previous: Task?, memos: List<String>, subs: List<Pair<String, Boolean>>) = write {
        val id = if (task.id == 0L) dao.insertTask(task) else {
            dao.updateTask(task)
            task.id
        }
        if (previous != null && (previous.mode != task.mode || previous.unit != task.unit)) {
            dao.deleteCompletionsOf(id)
        }
        dao.deleteMemosOf(id)
        memos.forEachIndexed { i, m -> dao.insertMemo(Memo(taskId = id, text = m, position = i)) }
        dao.deleteSubTasksOf(id)
        subs.forEachIndexed { i, s ->
            dao.insertSubTask(SubTask(taskId = id, text = s.first, done = s.second, position = i))
        }
    }

    fun deleteTask(id: Long) = write { dao.deleteTaskById(id) }

    fun toggle(task: Task, date: LocalDate) = write { toggleCompletion(dao, task, date) }

    fun toggleSub(sub: SubTask) = write { dao.updateSubTask(sub.copy(done = !sub.done)) }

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
