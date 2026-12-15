package com.ashwath.ffl.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ashwath.ffl.data.model.Period
import kotlinx.coroutines.flow.Flow

@Dao
interface PeriodDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(period: Period): Long

    @Update
    suspend fun update(period: Period)

    /** The open period — the one still being sorted. */
    @Query("SELECT * FROM periods WHERE closedAtMs IS NULL ORDER BY startEpochDay DESC LIMIT 1")
    fun observeOpen(): Flow<Period?>

    @Query("SELECT * FROM periods WHERE closedAtMs IS NULL ORDER BY startEpochDay DESC LIMIT 1")
    suspend fun getOpen(): Period?

    @Query("SELECT * FROM periods ORDER BY startEpochDay DESC")
    fun observeAll(): Flow<List<Period>>
}
