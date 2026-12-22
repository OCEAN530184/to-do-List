package com.example.todo.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Long,
    /** 언젠가 화면과 고르기 목록의 순서 */
    @ColumnInfo(defaultValue = "0") val position: Int = 0
)

/**
 * unit: MONTH / WEEK / DAY / NONE(무기한)
 * mode: REPEAT(반복) / DATE(날짜 지정)
 * weekdays: 비트마스크 (bit0=월 ... bit6=일), 0이면 전체 요일
 * dayOfMonth: 월 반복일 때 매월 N일, 0이면 매일 표시
 * startDate/endDate: yyyy-MM-dd
 */
@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** 중요도: 0 보통, 1 중요, 2 아주 중요 */
    val priority: Int = 0,
    /** 0 = 카테고리 없음 */
    val categoryId: Long = 0,
    val unit: String = "DAY",
    val mode: String = "DATE",
    val weekdays: Int = 0,
    val dayOfMonth: Int = 0,
    val startDate: String? = null,
    val endDate: String? = null,
    val time: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val lastDoneAt: Long = 0,
    /** 알림: -1 = 설정의 기본값, -2 = 알림 없음, 0 이상 = 몇 분 전 */
    @ColumnInfo(defaultValue = "-1") val alarm: Int = -1
)

@Entity(
    tableName = "memos",
    foreignKeys = [ForeignKey(
        entity = Task::class,
        parentColumns = ["id"],
        childColumns = ["taskId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("taskId")]
)
data class Memo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val text: String,
    val position: Int = 0
)

@Entity(
    tableName = "subtasks",
    foreignKeys = [ForeignKey(
        entity = Task::class,
        parentColumns = ["id"],
        childColumns = ["taskId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("taskId")]
)
data class SubTask(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val text: String,
    val done: Boolean = false,
    val position: Int = 0
)

/** 완료 기록. 반복 할 일은 dateKey = 날짜(yyyy-MM-dd), 그 외는 "all" */
@Entity(
    tableName = "completions",
    primaryKeys = ["taskId", "dateKey"],
    foreignKeys = [ForeignKey(
        entity = Task::class,
        parentColumns = ["id"],
        childColumns = ["taskId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("taskId")]
)
data class Completion(
    val taskId: Long,
    val dateKey: String,
    val doneAt: Long = System.currentTimeMillis()
)

/** 메모장 폴더. parentId 0 = 맨 바깥, 그 외에는 들어 있는 폴더 */
@Entity(tableName = "note_folders")
data class NoteFolder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Long,
    @ColumnInfo(defaultValue = "0") val parentId: Long = 0,
    @ColumnInfo(defaultValue = "0") val position: Int = 0
)

/** 메모장의 메모 (할 일에 붙는 Memo 와는 별개). folderId 0 = 미분류 */
@Entity(tableName = "notes")
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val folderId: Long = 0,
    val title: String,
    val body: String,
    val createdAt: Long,
    val updatedAt: Long
)

/** 반복 할 일의 하위 작업 완료 기록. 날짜(yyyy-MM-dd)마다 따로 남습니다. */
@Entity(
    tableName = "sub_done",
    primaryKeys = ["subId", "dateKey"],
    foreignKeys = [ForeignKey(
        entity = SubTask::class,
        parentColumns = ["id"],
        childColumns = ["subId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("subId")]
)
data class SubDone(val subId: Long, val dateKey: String)
