package com.example.todo.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Category::class, Task::class, Memo::class, SubTask::class, Completion::class, NoteFolder::class, Note::class, SubDone::class],
    version = 5,
    exportSchema = false
)
abstract class TodoDatabase : RoomDatabase() {
    abstract fun dao(): TodoDao

    companion object {
        @Volatile
        private var instance: TodoDatabase? = null

        /** 1 → 2: 메모장 표 두 개를 추가합니다. 기존 할 일 데이터는 그대로 둡니다. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `note_folders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, `color` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`folderId` INTEGER NOT NULL, `title` TEXT NOT NULL, `body` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
                )
            }
        }

        /** 2 → 3: 2번(중요)과 3번(급함) 칸의 자리를 바꿔서, 기존 할 일도 뜻에 맞는 칸으로 옮깁니다. */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE tasks SET priority = 5 - priority WHERE priority IN (2, 3)")
            }
        }

        /** 3 → 4: 폴더 안에 폴더를 넣을 수 있게 합니다. 기존 폴더는 모두 맨 바깥에 둡니다. */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `note_folders` ADD COLUMN `parentId` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** 4 → 5: 할 일마다 알림 시각, 반복 할 일의 날짜별 하위 작업 체크 */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `alarm` INTEGER NOT NULL DEFAULT -1")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sub_done` (`subId` INTEGER NOT NULL, `dateKey` TEXT NOT NULL, " +
                        "PRIMARY KEY(`subId`, `dateKey`), FOREIGN KEY(`subId`) REFERENCES `subtasks`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sub_done_subId` ON `sub_done` (`subId`)")
            }
        }

        fun get(context: Context): TodoDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TodoDatabase::class.java,
                    "todo.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5).addCallback(object : RoomDatabase.Callback() {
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
