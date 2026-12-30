package net.eggc.ryoikumemo.data.local

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import net.eggc.ryoikumemo.data.StampItem
import net.eggc.ryoikumemo.data.StampType
import net.eggc.ryoikumemo.data.TimelineChanges
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

class TimelineLocalDataSource(
    private val stampDao: TimelineStampDao,
    private val cursorDao: TimelineCursorDao,
) {
    private fun monthRange(dateInMonth: LocalDate): Pair<Long, Long> {
        val startOfMonth = dateInMonth.with(TemporalAdjusters.firstDayOfMonth())
        val startTimestamp = startOfMonth.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val endTimestamp = startOfMonth.plusMonths(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return startTimestamp to endTimestamp
    }

    fun observeMonth(ownerId: String, noteId: String, dateInMonth: LocalDate): Flow<List<StampItem>> {
        val (startTimestamp, endTimestamp) = monthRange(dateInMonth)
        return stampDao.observeByMonth(ownerId, noteId, startTimestamp, endTimestamp)
            .map { entities -> entities.map { it.toModel() } }
    }

    suspend fun getAll(ownerId: String, noteId: String): List<StampItem> {
        return stampDao.listAll(ownerId, noteId).map { it.toModel() }
    }

    suspend fun getSince(ownerId: String, noteId: String, fromTimestamp: Long): List<StampItem> {
        return stampDao.listSince(ownerId, noteId, fromTimestamp).map { it.toModel() }
    }

    suspend fun getByTimestamp(ownerId: String, noteId: String, timestamp: Long): StampItem? {
        return stampDao.getByTimestamp(ownerId, noteId, timestamp)?.toModel()
    }

    suspend fun getNoteSuggestions(ownerId: String, noteId: String, type: StampType): List<String> {
        return stampDao.listRecentNotes(ownerId, noteId, type.name)
    }

    suspend fun upsertAll(ownerId: String, noteId: String, items: List<StampItem>) {
        if (items.isEmpty()) return
        stampDao.upsertAll(items.map { it.toEntity(ownerId, noteId) })
    }

    suspend fun deleteByTimestamp(ownerId: String, noteId: String, timestamp: Long) {
        stampDao.deleteByTimestamp(ownerId, noteId, timestamp)
    }

    suspend fun replace(ownerId: String, noteId: String, oldTimestamp: Long, item: StampItem) {
        stampDao.replace(oldTimestamp, item.toEntity(ownerId, noteId))
    }

    suspend fun getCursor(ownerId: String, noteId: String): Long? {
        return cursorDao.get(ownerId, noteId)
    }

    /** サーバーの差分を反映する。途中で終了しても取り直せるように、cursor は最後に進める */
    suspend fun apply(ownerId: String, noteId: String, changes: TimelineChanges) {
        upsertAll(ownerId, noteId, changes.upserts)
        changes.deletedTimestamps.forEach { deleteByTimestamp(ownerId, noteId, it) }
        changes.cursor?.let {
            val current = cursorDao.get(ownerId, noteId) ?: 0L
            cursorDao.upsert(TimelineCursorEntity(ownerId, noteId, maxOf(current, it)))
        }
    }
}
