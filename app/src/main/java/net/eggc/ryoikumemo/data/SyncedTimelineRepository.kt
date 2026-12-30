package net.eggc.ryoikumemo.data

import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.eggc.ryoikumemo.data.local.TimelineLocalDataSource
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "SyncedTimelineRepo"
private const val STOP_TIMEOUT_MS = 5_000L

/**
 * Room を表示の元にして、Firestore との差分を同期するタイムラインのリポジトリ
 */
class SyncedTimelineRepository(
    private val remote: FirestoreTimelineDataSource,
    private val local: TimelineLocalDataSource,
    private val scope: CoroutineScope,
) : TimelineRepository {

    private val syncs = ConcurrentHashMap<Pair<String, String>, SharedFlow<Unit>>()

    /** ノート単位の同期。月を切り替えても購読を張り直さないように共有する */
    private fun sync(ownerId: String, noteId: String): SharedFlow<Unit> =
        syncs.getOrPut(ownerId to noteId) {
            flow {
                val cursor = local.getCursor(ownerId, noteId)
                remote.observeChanges(ownerId, noteId, cursor).collect { changes ->
                    local.apply(ownerId, noteId, changes)
                    emit(Unit)
                }
            }
                .catch {
                    Log.e(TAG, "sync failed: $ownerId/$noteId", it)
                    emit(Unit)
                }
                .flowOn(Dispatchers.IO)
                .shareIn(
                    scope,
                    SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS, replayExpirationMillis = 0),
                    replay = 1,
                )
        }

    override fun getTimelineItemsForMonthFlow(
        ownerId: String,
        noteId: String,
        dateInMonth: LocalDate,
    ): Flow<List<TimelineItem>> = channelFlow<List<TimelineItem>> {
        val neverSynced = local.getCursor(ownerId, noteId) == null
        val firstSync = CompletableDeferred<Unit>()
        launch { sync(ownerId, noteId).collect { firstSync.complete(Unit) } }
        // 初回の同期前は端末が空なので、「記録なし」を表示しないように待つ
        if (neverSynced) firstSync.await()

        local.observeMonth(ownerId, noteId, dateInMonth).collect { send(it) }
    }.distinctUntilChanged().flowOn(Dispatchers.IO)

    override suspend fun getAllStampItems(ownerId: String, noteId: String): List<StampItem> {
        val changes = remote.fetchChanges(ownerId, noteId, local.getCursor(ownerId, noteId))
        local.apply(ownerId, noteId, changes)
        return local.getAll(ownerId, noteId)
    }

    override suspend fun getStampItemsSince(ownerId: String, noteId: String, fromTimestamp: Long): List<StampItem> {
        return local.getSince(ownerId, noteId, fromTimestamp)
    }

    override suspend fun getStampItem(ownerId: String, noteId: String, timestamp: Long): StampItem? {
        return local.getByTimestamp(ownerId, noteId, timestamp)
    }

    override suspend fun getStampNoteSuggestions(ownerId: String, noteId: String, type: StampType): List<String> {
        return local.getNoteSuggestions(ownerId, noteId, type)
    }

    // 画面を離れて中断されると端末とサーバーの内容がずれるので、両方の書き込みが終わるまで中断しない

    override suspend fun saveStamp(ownerId: String, noteId: String, stampType: StampType, note: String, timestamp: Long) {
        val unused = findUnusedTimestamp(ownerId, noteId, timestamp)
        saveStamps(ownerId, noteId, listOf(StampItem(unused, stampType, note, remote.operatorName)))
    }

    override suspend fun updateStamp(ownerId: String, noteId: String, original: StampItem, note: String, timestamp: Long) {
        if (timestamp == original.timestamp) {
            saveStamps(ownerId, noteId, listOf(StampItem(timestamp, original.type, note, remote.operatorName)))
            return
        }
        val unused = findUnusedTimestamp(ownerId, noteId, timestamp)
        val updated = StampItem(unused, original.type, note, remote.operatorName)
        withContext(NonCancellable) {
            local.replace(ownerId, noteId, original.timestamp, updated)
            remote.replaceStamp(ownerId, noteId, original, updated)
        }
    }

    /** 日時が記録の識別子なので、使われていれば別の記録を上書きしないようにずらす */
    private suspend fun findUnusedTimestamp(ownerId: String, noteId: String, timestamp: Long): Long {
        var unused = timestamp
        while (local.getByTimestamp(ownerId, noteId, unused) != null) unused += 1
        return unused
    }

    override suspend fun saveStamps(ownerId: String, noteId: String, stamps: List<StampItem>) {
        withContext(NonCancellable) {
            local.upsertAll(ownerId, noteId, stamps)
            remote.saveStamps(ownerId, noteId, stamps)
        }
    }

    override suspend fun deleteTimelineItem(ownerId: String, noteId: String, item: TimelineItem) {
        if (item is StampItem) {
            withContext(NonCancellable) {
                local.deleteByTimestamp(ownerId, noteId, item.timestamp)
                remote.deleteStamp(ownerId, noteId, item)
            }
        }
    }
}
