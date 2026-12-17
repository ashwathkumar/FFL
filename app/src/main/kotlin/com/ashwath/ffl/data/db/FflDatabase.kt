package com.ashwath.ffl.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.ashwath.ffl.data.model.Area
import com.ashwath.ffl.data.model.Assignment
import com.ashwath.ffl.data.model.LowCapacitySpan
import com.ashwath.ffl.data.model.Period
import com.ashwath.ffl.data.model.Task
import com.ashwath.ffl.data.model.TaskList
import com.ashwath.ffl.data.model.TaskSeries

@Database(
    entities = [
        Area::class,
        Period::class,
        Assignment::class,
        LowCapacitySpan::class,
        Task::class,
        TaskSeries::class,
        TaskList::class
    ],
    version = 8,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class FflDatabase : RoomDatabase() {
    abstract fun areaDao(): AreaDao
    abstract fun periodDao(): PeriodDao
    abstract fun assignmentDao(): AssignmentDao
    abstract fun lowCapacityDao(): LowCapacityDao
    abstract fun taskDao(): TaskDao
    abstract fun taskSeriesDao(): TaskSeriesDao
    abstract fun taskListDao(): TaskListDao
    abstract fun backupDao(): BackupDao

    companion object {
        const val NAME = "ffl.db"
    }
}
