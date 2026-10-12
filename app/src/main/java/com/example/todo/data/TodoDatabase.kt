package com.example.todo.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Category::class, Task::class, Memo::class, SubTask::class, Completion::class],
    version = 1,
    exportSchema = false
)
abstract class TodoDatabase : RoomDatabase() {
    abstract fun dao(): TodoDao

    companion object {
        @Volatile
        private var instance: TodoDatabase? = null

        fun get(context: Context): TodoDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TodoDatabase::class.java,
                    "todo.db"
                ).addCallback(object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        listOf(
                            "업무" to 0xFFA9C1E6L,
                            "개인" to 0xFFF2BCBCL,
                            "건강" to 0xFFB2DCBFL,
                            "공부" to 0xFFF3DC9BL
                        ).forEach { (name, color) ->
                            db.execSQL("INSERT INTO categories (name, color) VALUES ('$name', $color)")
                        }
                    }
                }).build().also { instance = it }
            }
    }
}
