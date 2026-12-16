package com.ashwath.ffl.data.repository

import com.ashwath.ffl.data.db.AreaDao
import com.ashwath.ffl.data.db.AssignmentDao
import com.ashwath.ffl.data.db.PeriodDao
import com.ashwath.ffl.data.model.Area
import com.ashwath.ffl.data.model.AreaAssignment
import com.ashwath.ffl.data.model.Assignment
import com.ashwath.ffl.data.model.Period
import com.ashwath.ffl.data.model.Tier
import com.ashwath.ffl.notifications.DigestNotifier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlanRepository @Inject constructor(
    private val areaDao: AreaDao,
    private val periodDao: PeriodDao,
    private val assignmentDao: AssignmentDao,
    private val digestNotifier: DigestNotifier
) {

    private val seedMutex = Mutex()

    val openPeriod: Flow<Period?> = periodDao.observeOpen()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val openBoard: Flow<List<AreaAssignment>> = periodDao.observeOpen()
        .flatMapLatest { period ->
            if (period == null) flowOf(emptyList())
            else assignmentDao.observeForPeriod(period.id)
        }

    /**
     * Makes sure there is something to look at on a first run. Creates the
     * calendar quarter containing today and nothing else — no sample areas,
     * because a board pre-filled with someone else's priorities is noise.
     */
    suspend fun ensureOpenPeriod(today: LocalDate = LocalDate.now()): Period =
        seedMutex.withLock {
            periodDao.getOpen() ?: run {
                val period = Period.quarterOf(today)
                val id = periodDao.insert(period)
                period.copy(id = id)
            }
        }

    suspend fun updatePeriod(period: Period) = periodDao.update(period)

    /** Creates an area and places it on the open period in one step. */
    suspend fun addArea(name: String, tier: Tier, intention: String? = null) {
        val period = ensureOpenPeriod()
        val areaId = areaDao.insert(Area(name = name.trim()))
        assignmentDao.upsert(
            Assignment(
                periodId = period.id,
                areaId = areaId,
                tier = tier,
                intention = intention?.trim()?.ifBlank { null },
                sortOrder = assignmentDao.maxSortOrder(period.id) + 1
            )
        )
        digestNotifier.refreshIfShowing()
    }

    suspend fun renameArea(areaId: Long, name: String) {
        val area = areaDao.getById(areaId) ?: return
        areaDao.update(area.copy(name = name.trim()))
        digestNotifier.refreshIfShowing()
    }

    suspend fun moveTo(areaId: Long, tier: Tier) {
        val period = ensureOpenPeriod()
        assignmentDao.setTier(period.id, areaId, tier)
        digestNotifier.refreshIfShowing()
    }

    suspend fun setIntention(areaId: Long, intention: String?) {
        val period = ensureOpenPeriod()
        assignmentDao.setIntention(period.id, areaId, intention?.trim()?.ifBlank { null })
    }

    /**
     * Takes an area off the board and out of the way. Archiving rather than
     * deleting keeps past periods honest once reviews exist.
     */
    suspend fun archiveArea(areaId: Long) {
        areaDao.archive(areaId, System.currentTimeMillis())
        digestNotifier.refreshIfShowing()
    }
}
