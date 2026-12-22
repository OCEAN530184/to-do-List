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
    // tasks
    @Query("SELECT * FROM tasks ORDER BY createdAt DESC, id DESC")
    fun observeTasks(): Flow<List<Task>>

    @Query("SELECT * FROM tasks ORDER BY createdAt DESC, id DESC")
    suspend fun getTasks(): List<Task>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getTask(id: Long): Task?

    @Insert
    suspend fun insertTask(task: Task): Long

    @Update
    suspend fun updateTask(task: Task)

    @Delete
    suspend fun deleteTask(task: Task)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTaskById(id: Long)

    @Query("DELETE FROM tasks")
    suspend fun clearTasks()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(list: List<Task>)

    @Query("UPDATE tasks SET lastDoneAt = :time WHERE id = :taskId")
    suspend fun setLastDone(taskId: Long, time: Long)

    @Query("UPDATE tasks SET createdAt = :value WHERE id = :id")
    suspend fun setCreatedAt(id: Long, value: Long)

    @Query("UPDATE tasks SET categoryId = :to WHERE categoryId = :from")
    suspend fun moveCategory(from: Long, to: Long)

    // categories
    @Query("SELECT * FROM categories ORDER BY position, id")
    fun observeCategories(): Flow<List<Category>>

    @Query("SELECT * FROM categories ORDER BY position, id")
    suspend fun getCategories(): List<Category>

    @Insert
    suspend fun insertCategory(category: Category): Long

    @Update
    suspend fun updateCategory(category: Category)

    @Delete
    suspend fun deleteCategory(category: Category)

    @Query("DELETE FROM categories")
    suspend fun clearCategories()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(list: List<Category>)

    // memos
    @Query("SELECT * FROM memos ORDER BY position, id")
    fun observeMemos(): Flow<List<Memo>>

    @Query("SELECT * FROM memos ORDER BY position, id")
    suspend fun getMemos(): List<Memo>

    @Insert
    suspend fun insertMemo(memo: Memo): Long

    @Query("DELETE FROM memos WHERE taskId = :taskId")
    suspend fun deleteMemosOf(taskId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemos(list: List<Memo>)

    // subtasks
    @Query("SELECT * FROM subtasks ORDER BY position, id")
    fun observeSubTasks(): Flow<List<SubTask>>

    @Query("SELECT * FROM subtasks ORDER BY position, id")
    suspend fun getSubTasks(): List<SubTask>

    @Insert
    suspend fun insertSubTask(subTask: SubTask): Long

    @Update
    suspend fun updateSubTask(subTask: SubTask)

    @Query("SELECT * FROM subtasks WHERE taskId = :taskId")
    suspend fun getSubTasksOf(taskId: Long): List<SubTask>

    @Query("DELETE FROM subtasks WHERE id = :id")
    suspend fun deleteSubTaskById(id: Long)

    // 반복 할 일의 날짜별 하위 작업 체크
    @Query("SELECT * FROM sub_done")
    fun observeSubDone(): Flow<List<SubDone>>

    @Query("SELECT * FROM sub_done")
    suspend fun getSubDone(): List<SubDone>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addSubDone(x: SubDone)

    @Query("DELETE FROM sub_done WHERE subId = :subId AND dateKey = :dateKey")
    suspend fun removeSubDone(subId: Long, dateKey: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubDones(list: List<SubDone>)

    @Query("DELETE FROM subtasks WHERE taskId = :taskId")
    suspend fun deleteSubTasksOf(taskId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubTasks(list: List<SubTask>)

    // completions
    @Query("SELECT * FROM completions")
    fun observeCompletions(): Flow<List<Completion>>

    @Query("SELECT * FROM completions")
    suspend fun getCompletions(): List<Completion>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addCompletion(completion: Completion)

    @Query("DELETE FROM completions WHERE taskId = :taskId AND dateKey = :dateKey")
    suspend fun removeCompletion(taskId: Long, dateKey: String)

    @Query("SELECT COUNT(*) FROM completions WHERE taskId = :taskId AND dateKey = :dateKey")
    suspend fun completionCount(taskId: Long, dateKey: String): Int

    @Query("DELETE FROM completions WHERE taskId = :taskId")
    suspend fun deleteCompletionsOf(taskId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompletions(list: List<Completion>)

    // note folders (메모장 폴더)
    @Query("UPDATE categories SET position = :pos WHERE id = :id")
    suspend fun setCategoryPosition(id: Long, pos: Int)

    @Query("UPDATE note_folders SET position = :pos WHERE id = :id")
    suspend fun setFolderPosition(id: Long, pos: Int)

    @Query("UPDATE tasks SET startDate = :date, endDate = NULL WHERE id = :id")
    suspend fun moveToDate(id: Long, date: String)

    @Query("SELECT * FROM note_folders ORDER BY position, id")
    fun observeNoteFolders(): Flow<List<NoteFolder>>

    @Query("SELECT * FROM note_folders ORDER BY position, id")
    suspend fun getNoteFolders(): List<NoteFolder>

    @Insert
    suspend fun insertNoteFolder(folder: NoteFolder): Long

    @Update
    suspend fun updateNoteFolder(folder: NoteFolder)

    @Delete
    suspend fun deleteNoteFolder(folder: NoteFolder)

    @Query("UPDATE note_folders SET parentId = :to WHERE parentId = :from")
    suspend fun moveNoteFolders(from: Long, to: Long)

    @Query("DELETE FROM note_folders")
    suspend fun clearNoteFolders()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNoteFolders(list: List<NoteFolder>)

    // notes (메모장)
    @Query("SELECT * FROM notes ORDER BY createdAt DESC, id DESC")
    fun observeNotes(): Flow<List<Note>>

    @Query("SELECT * FROM notes ORDER BY createdAt DESC, id DESC")
    suspend fun getNotes(): List<Note>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putNote(note: Note)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNoteById(id: Long)

    @Query("UPDATE notes SET folderId = :to WHERE folderId = :from")
    suspend fun moveNotes(from: Long, to: Long)

    @Query("DELETE FROM notes")
    suspend fun clearNotes()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotes(list: List<Note>)
}
