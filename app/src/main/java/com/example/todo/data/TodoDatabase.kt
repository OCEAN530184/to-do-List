package com.example.todo.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Category::class, Task::class, Memo::class, SubTask::class, Completion::class, NoteFolder::class, Note::class, SubDone::class],
    version = 6,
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

        /**
         * 5 → 6: 기억노트로 바뀌면서
         * - 네 칸 우선순위를 중요도(0 보통 · 1 중요 · 2 아주 중요)로 옮기고
         * - 카테고리와 폴더에 순서를 붙입니다.
         */
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE tasks SET priority = CASE priority WHEN 1 THEN 2 WHEN 2 THEN 1 WHEN 3 THEN 1 ELSE 0 END")
                db.execSQL("ALTER TABLE `categories` ADD COLUMN `position` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `note_folders` ADD COLUMN `position` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE categories SET position = id")
                db.execSQL("UPDATE note_folders SET position = id")
            }
        }

        /** 예전 네 칸 우선순위(1~4)를 중요도로 */
        fun importanceOf(oldPriority: Int): Int = when (oldPriority) {
            1 -> 2
            2, 3 -> 1
            else -> 0
        }

        fun get(context: Context): TodoDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TodoDatabase::class.java,
                    "todo.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6).addCallback(object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        listOf("일", "집", "공부").forEachIndexed { i, name ->
                            db.execSQL("INSERT INTO categories (name, color, position) VALUES ('$name', 0, $i)")
                        }
                    }
                }).build().also { instance = it }
            }
    }
}
