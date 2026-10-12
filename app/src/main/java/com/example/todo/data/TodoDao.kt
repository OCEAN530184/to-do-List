package com.example.todo.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TodoDao {
    @Query("SELECT * FROM tasks ORDER BY createdAt, id")
    fun observeTasks(): Flow<List<Task>>

    @Insert
    suspend fun insertTask(task: Task): Long

    @Update
    suspend fun updateTask(task: Task)

    @Delete
    suspend fun deleteTask(task: Task)

    @Query("SELECT * FROM categories ORDER BY id")
    fun observeCategories(): Flow<List<Category>>

    @Insert
    suspend fun insertCategory(category: Category): Long

    @Query("SELECT * FROM memos ORDER BY position, id")
    fun observeMemos(): Flow<List<Memo>>

    @Insert
    suspend fun insertMemo(memo: Memo): Long

    @Delete
    suspend fun deleteMemo(memo: Memo)

    @Query("SELECT * FROM subtasks ORDER BY position, id")
    fun observeSubTasks(): Flow<List<SubTask>>

    @Insert
    suspend fun insertSubTask(subTask: SubTask): Long

    @Update
    suspend fun updateSubTask(subTask: SubTask)

    @Delete
    suspend fun deleteSubTask(subTask: SubTask)

    @Query("SELECT * FROM completions")
    fun observeCompletions(): Flow<List<Completion>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addCompletion(completion: Completion)

    @Query("DELETE FROM completions WHERE taskId = :taskId AND dateKey = :dateKey")
    suspend fun removeCompletion(taskId: Long, dateKey: String)

    @Query("SELECT COUNT(*) FROM completions WHERE taskId = :taskId AND dateKey = :dateKey")
    suspend fun completionCount(taskId: Long, dateKey: String): Int

    @Query("UPDATE tasks SET lastDoneAt = :time WHERE id = :taskId")
    suspend fun setLastDone(taskId: Long, time: Long)
}
