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
