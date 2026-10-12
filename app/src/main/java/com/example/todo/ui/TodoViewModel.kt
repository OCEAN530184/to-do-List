package com.example.todo.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.todo.data.Category
import com.example.todo.data.Completion
import com.example.todo.data.Task
import com.example.todo.data.TodoDatabase
import com.example.todo.domain.completionId
import com.example.todo.domain.doneKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class TodoViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = TodoDatabase.get(app).dao()

    val tasks: StateFlow<List<Task>> = dao.observeTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<Category>> = dao.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** "taskId|dateKey" 집합 */
    val completions: StateFlow<Set<String>> = dao.observeCompletions()
        .map { list -> list.map { completionId(it.taskId, it.dateKey) }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    fun addTask(task: Task) {
        viewModelScope.launch { dao.insertTask(task) }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch { dao.deleteTask(task) }
    }

    fun toggle(task: Task, date: LocalDate) {
        viewModelScope.launch {
            val key = task.doneKey(date)
            if (dao.completionCount(task.id, key) > 0) {
                dao.removeCompletion(task.id, key)
            } else {
                dao.addCompletion(Completion(task.id, key))
                dao.setLastDone(task.id, System.currentTimeMillis())
            }
        }
    }
}
