package com.ashwath.ffl.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.ashwath.ffl.data.model.LowCapacitySpan
import kotlinx.coroutines.flow.Flow

@Dao
interface LowCapacityDao {

    @Insert
    suspend fun insert(span: LowCapacitySpan): Long

    /** The span still running, if the user is in one. */
    @Query("SELECT * FROM low_capacity_spans WHERE endedAtMs IS NULL ORDER BY startedAtMs DESC LIMIT 1")
    fun observeOpen(): Flow<LowCapacitySpan?>

    @Query("SELECT * FROM low_capacity_spans WHERE endedAtMs IS NULL ORDER BY startedAtMs DESC LIMIT 1")
    suspend fun getOpen(): LowCapacitySpan?

    @Query("UPDATE low_capacity_spans SET endedAtMs = :nowMs WHERE endedAtMs IS NULL")
    suspend fun closeAllOpen(nowMs: Long)

    @Query("SELECT * FROM low_capacity_spans ORDER BY startedAtMs DESC")
    fun observeAll(): Flow<List<LowCapacitySpan>>

    /**
     * Spans that touch a stretch of time, for a period review.
     *
     * A span that is still open counts up to the end of the stretch rather
     * than being skipped: easing off right now is the most relevant case
     * there is, not an incomplete record to be ignored.
     */
    @Query("""
        SELECT * FROM low_capacity_spans
        WHERE startedAtMs < :toMs
          AND (endedAtMs IS NULL OR endedAtMs > :fromMs)
        ORDER BY startedAtMs ASC
    """)
    suspend fun spansOverlapping(fromMs: Long, toMs: Long): List<LowCapacitySpan>
}
