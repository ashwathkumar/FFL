package com.ashwath.ffl.di

import android.content.Context
import androidx.room.Room
import com.ashwath.ffl.data.db.AreaDao
import com.ashwath.ffl.data.db.AssignmentDao
import com.ashwath.ffl.data.db.BackupDao
import com.ashwath.ffl.data.db.FflDatabase
import com.ashwath.ffl.data.db.LowCapacityDao
import com.ashwath.ffl.data.db.MIGRATION_1_2
import com.ashwath.ffl.data.db.MIGRATION_2_3
import com.ashwath.ffl.data.db.MIGRATION_3_4
import com.ashwath.ffl.data.db.MIGRATION_4_5
import com.ashwath.ffl.data.db.MIGRATION_5_6
import com.ashwath.ffl.data.db.MIGRATION_6_7
import com.ashwath.ffl.data.db.MIGRATION_7_8
import com.ashwath.ffl.data.db.PeriodDao
import com.ashwath.ffl.data.db.TaskDao
import com.ashwath.ffl.data.db.TaskListDao
import com.ashwath.ffl.data.db.TaskSeriesDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): FflDatabase =
        Room.databaseBuilder(context, FflDatabase::class.java, FflDatabase.NAME)
            .addMigrations(
                MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5,
                MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8
            )
            .build()

    @Provides
    fun provideAreaDao(db: FflDatabase): AreaDao = db.areaDao()

    @Provides
    fun providePeriodDao(db: FflDatabase): PeriodDao = db.periodDao()

    @Provides
    fun provideAssignmentDao(db: FflDatabase): AssignmentDao = db.assignmentDao()

    @Provides
    fun provideLowCapacityDao(db: FflDatabase): LowCapacityDao = db.lowCapacityDao()

    @Provides
    fun provideTaskDao(db: FflDatabase): TaskDao = db.taskDao()

    @Provides
    fun provideTaskSeriesDao(db: FflDatabase): TaskSeriesDao = db.taskSeriesDao()

    @Provides
    fun provideTaskListDao(db: FflDatabase): TaskListDao = db.taskListDao()

    @Provides
    fun provideBackupDao(db: FflDatabase): BackupDao = db.backupDao()
}
