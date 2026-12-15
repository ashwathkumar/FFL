package com.ashwath.ffl.data.repository

import com.ashwath.ffl.data.db.LowCapacityDao
import com.ashwath.ffl.data.model.LowCapacitySpan
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Low-capacity mode: a state the user declares, never one the app infers.
 *
 * While it is on the board shows Floor only. Focus is not deleted or failed —
 * it is out of sight until the user says otherwise.
 */
@Singleton
class CapacityRepository @Inject constructor(
    private val lowCapacityDao: LowCapacityDao
) {

    val openSpan: Flow<LowCapacitySpan?> = lowCapacityDao.observeOpen()

    val allSpans: Flow<List<LowCapacitySpan>> = lowCapacityDao.observeAll()

    suspend fun start(note: String? = null) {
        if (lowCapacityDao.getOpen() != null) return
        lowCapacityDao.insert(
            LowCapacitySpan(
                startedAtMs = System.currentTimeMillis(),
                note = note?.trim()?.ifBlank { null }
            )
        )
    }

    suspend fun end() {
        lowCapacityDao.closeAllOpen(System.currentTimeMillis())
    }
}
