package com.example.todo.data

import com.example.todo.domain.Data
import com.example.todo.domain.buildData
import com.example.todo.domain.doneKey
import java.time.LocalDate

suspend fun toggleCompletion(dao: TodoDao, task: Task, date: LocalDate) {
    val key = task.doneKey(date)
    if (dao.completionCount(task.id, key) > 0) {
        dao.removeCompletion(task.id, key)
    } else {
        dao.addCompletion(Completion(task.id, key))
        dao.setLastDone(task.id, System.currentTimeMillis())
    }
}

suspend fun loadData(dao: TodoDao): Data = buildData(
    dao.getTasks(),
    dao.getCategories(),
    dao.getMemos(),
    dao.getSubTasks(),
    dao.getCompletions(),
    dao.getSubDone()
)
