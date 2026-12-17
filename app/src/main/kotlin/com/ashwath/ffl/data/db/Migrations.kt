package com.ashwath.ffl.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Adds the tasks table. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `tasks` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `notes` TEXT,
                `areaId` INTEGER,
                `dueEpochDay` INTEGER,
                `completedAtMs` INTEGER,
                `createdAtMs` INTEGER NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                FOREIGN KEY(`areaId`) REFERENCES `areas`(`id`)
                    ON UPDATE NO ACTION ON DELETE SET NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_areaId` ON `tasks` (`areaId`)")
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_tasks_dueEpochDay` ON `tasks` (`dueEpochDay`)"
        )
    }
}

/** Adds a per-task reminder instant. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `remindAtMs` INTEGER")
    }
}

/**
 * Adds repeating tasks and time-of-day windows.
 *
 * `tasks.seriesId` carries no foreign key: SQLite will not add a constraint to
 * an existing table, and recreating `tasks` to gain one would be a lot of
 * copying for a rule the repository already keeps.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `seriesId` INTEGER")
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `startMinuteOfDay` INTEGER")
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `endMinuteOfDay` INTEGER")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_seriesId` ON `tasks` (`seriesId`)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `task_series` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `notes` TEXT,
                `areaId` INTEGER,
                `rule` TEXT NOT NULL,
                `weekdays` INTEGER NOT NULL,
                `dayOfMonth` INTEGER NOT NULL,
                `startEpochDay` INTEGER NOT NULL,
                `endEpochDay` INTEGER,
                `startMinuteOfDay` INTEGER,
                `endMinuteOfDay` INTEGER,
                `remindAtStart` INTEGER NOT NULL,
                `filledThroughEpochDay` INTEGER NOT NULL,
                `createdAtMs` INTEGER NOT NULL,
                FOREIGN KEY(`areaId`) REFERENCES `areas`(`id`)
                    ON UPDATE NO ACTION ON DELETE SET NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_task_series_areaId` ON `task_series` (`areaId`)"
        )
    }
}

/**
 * Lets a task sit in the day without adding to its count.
 *
 * Defaults to 1, so nothing already written down quietly stops counting.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `tasks` ADD COLUMN `countsTowardDay` INTEGER NOT NULL DEFAULT 1"
        )
        db.execSQL(
            "ALTER TABLE `task_series` ADD COLUMN `countsTowardDay` INTEGER NOT NULL DEFAULT 1"
        )
    }
}

/**
 * Adds persistent lists.
 *
 * `tasks.listId` carries no foreign key, for the same reason `seriesId` does
 * not: SQLite will not add a constraint to an existing table, and copying the
 * whole of `tasks` to gain one would buy nothing `ListRepository` does not
 * already do by hand when a list is deleted.
 *
 * `anytime` defaults to 1, which is what every row written before today meant
 * by having no date. Only tasks made inside a list start at 0, and that is
 * the whole difference between a list and the Anytime bucket.
 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `task_lists` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `createdAtMs` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `listId` INTEGER")
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `anytime` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_listId` ON `tasks` (`listId`)")
    }
}

/**
 * Lets a list carry a colour.
 *
 * Nullable rather than defaulted: no colour is a real answer, and a column
 * that arrived with one would have quietly decided for every list already
 * there.
 */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `task_lists` ADD COLUMN `colorArgb` INTEGER")
    }
}

/**
 * Lets a repeat ring before it starts.
 *
 * Zero rather than null: every series written before today rang on time, and
 * that is what zero means. No reminder is still said by `remindAtStart`.
 */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `task_series` ADD COLUMN `remindLeadMinutes` INTEGER NOT NULL DEFAULT 0"
        )
    }
}
