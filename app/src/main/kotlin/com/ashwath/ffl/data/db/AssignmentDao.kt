package com.ashwath.ffl.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ashwath.ffl.data.model.AreaAssignment
import com.ashwath.ffl.data.model.Assignment
import com.ashwath.ffl.data.model.Tier
import kotlinx.coroutines.flow.Flow

@Dao
interface AssignmentDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(assignment: Assignment)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(assignments: List<Assignment>)

    @Query("""
        SELECT areas.*,
               assignments.tier AS tier,
               assignments.intention AS intention,
               assignments.sortOrder AS sortOrder
        FROM assignments
        INNER JOIN areas ON areas.id = assignments.areaId
        WHERE assignments.periodId = :periodId
          AND areas.archivedAtMs IS NULL
        ORDER BY assignments.sortOrder ASC, areas.name COLLATE NOCASE ASC
    """)
    fun observeForPeriod(periodId: Long): Flow<List<AreaAssignment>>

    /** One-shot version of [observeForPeriod], for building the digest. */
    @Query("""
        SELECT areas.*,
               assignments.tier AS tier,
               assignments.intention AS intention,
               assignments.sortOrder AS sortOrder
        FROM assignments
        INNER JOIN areas ON areas.id = assignments.areaId
        WHERE assignments.periodId = :periodId
          AND areas.archivedAtMs IS NULL
        ORDER BY assignments.sortOrder ASC, areas.name COLLATE NOCASE ASC
    """)
    suspend fun getBoardForPeriod(periodId: Long): List<AreaAssignment>

    @Query("SELECT * FROM assignments WHERE periodId = :periodId")
    suspend fun getForPeriod(periodId: Long): List<Assignment>

    @Query("UPDATE assignments SET tier = :tier WHERE periodId = :periodId AND areaId = :areaId")
    suspend fun setTier(periodId: Long, areaId: Long, tier: Tier)

    @Query("UPDATE assignments SET intention = :intention WHERE periodId = :periodId AND areaId = :areaId")
    suspend fun setIntention(periodId: Long, areaId: Long, intention: String?)

    @Query("DELETE FROM assignments WHERE periodId = :periodId AND areaId = :areaId")
    suspend fun remove(periodId: Long, areaId: Long)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM assignments WHERE periodId = :periodId")
    suspend fun maxSortOrder(periodId: Long): Int
}
