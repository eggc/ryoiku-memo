package net.eggc.ryoikumemo.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import net.eggc.ryoikumemo.data.local.RyoikuMemoDatabase
import net.eggc.ryoikumemo.data.local.TimelineLocalDataSource
import net.eggc.ryoikumemo.rule.FirestoreEmulatorRule
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class SyncedTimelineRepositoryTest {

    @get:Rule
    val emulatorRule = FirestoreEmulatorRule()

    private val month = LocalDate.of(2023, 10, 1)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private lateinit var database: RyoikuMemoDatabase
    private lateinit var local: TimelineLocalDataSource
    private lateinit var repository: SyncedTimelineRepository
    private lateinit var ownerId: String
    private lateinit var noteId: String

    @Before
    fun setUp() = runBlocking {
        database = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            RyoikuMemoDatabase::class.java,
        ).build()
        local = TimelineLocalDataSource(database.timelineStampDao(), database.timelineCursorDao())
        repository = SyncedTimelineRepository(
            FirestoreTimelineDataSource(emulatorRule.db, emulatorRule.auth),
            local,
            scope,
        )
        ownerId = emulatorRule.auth.currentUser!!.uid
        noteId = FirestoreNoteRepository(emulatorRule.db, emulatorRule.auth).createNote("Sync Test").id
    }

    @After
    fun tearDown() {
        scope.cancel()
        database.close()
    }

    private fun millis(day: Int, hour: Int = 12): Long =
        month.withDayOfMonth(day).atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun remoteDocument(timestamp: Long) =
        emulatorRule.db.collection("users").document(ownerId)
            .collection("notes").document(noteId)
            .collection("timeline").document(timestamp.toString())

    /** 他の端末や古いバージョンが書いた状態を作る */
    private suspend fun writeRemote(timestamp: Long, note: String, itemType: String = "stamp", updatedAt: Boolean = true) {
        val data = mutableMapOf<String, Any>(
            "itemType" to itemType,
            "timestamp" to timestamp,
            "type" to StampType.MEMO.name,
            "note" to note,
        )
        if (updatedAt) data["updatedAt"] = FieldValue.serverTimestamp()
        remoteDocument(timestamp).set(data).await()
    }

    /** 送信中に読むと書き込む前の内容が返ることがあるので、送信が終わってから読む */
    private suspend fun readRemote(timestamp: Long): DocumentSnapshot {
        emulatorRule.db.waitForPendingWrites().await()
        return remoteDocument(timestamp).get(Source.SERVER).await()
    }

    /** サーバーに保存された、削除されていない記録の内容 */
    private suspend fun remoteNotes(): List<String?> {
        emulatorRule.db.waitForPendingWrites().await()
        return emulatorRule.db.collection("users").document(ownerId)
            .collection("notes").document(noteId)
            .collection("timeline").orderBy("timestamp").get(Source.SERVER).await()
            .documents.filter { it.getString("itemType") == "stamp" }.map { it.getString("note") }
    }

    private suspend fun awaitNotes(vararg expected: String) {
        withTimeout(10_000) {
            repository.getTimelineItemsForMonthFlow(ownerId, noteId, month)
                .first { items -> items.map { (it as StampItem).note } == expected.toList() }
        }
    }

    @Test
    fun monthFlow_includesOnlyTheMonth() = runBlocking {
        repository.saveStamp(ownerId, noteId, StampType.MEMO, "Oct", millis(15))
        repository.saveStamp(ownerId, noteId, StampType.MEMO, "Nov", millis(31) + 24 * 60 * 60 * 1000L)

        awaitNotes("Oct")
    }

    @Test
    fun initialSync_readsDocumentsWithoutUpdatedAt() = runBlocking {
        writeRemote(millis(1), "legacy", updatedAt = false)

        awaitNotes("legacy")
    }

    @Test
    fun monthFlow_reflectsRemoteChangesWhileCollecting() = runBlocking<Unit> {
        writeRemote(millis(1), "first")
        withTimeout(20_000) {
            var added = false
            var deleted = false
            repository.getTimelineItemsForMonthFlow(ownerId, noteId, month).first { items ->
                val notes = items.map { (it as StampItem).note }
                if (!added && notes == listOf("first")) {
                    added = true
                    writeRemote(millis(2), "second")
                } else if (!deleted && notes == listOf("second", "first")) {
                    deleted = true
                    writeRemote(millis(1), "", itemType = "deleted")
                }
                deleted && notes == listOf("second")
            }
        }
    }

    @Test
    fun deleteTimelineItem_hidesItemAndLeavesMarkOnServer() = runBlocking {
        val item = StampItem(millis(3), StampType.MEMO, "To Delete")
        repository.saveStamp(ownerId, noteId, item.type, item.note, item.timestamp)

        repository.deleteTimelineItem(ownerId, noteId, item)

        assertNull(repository.getStampItem(ownerId, noteId, item.timestamp))
        val document = readRemote(item.timestamp)
        assertEquals("deleted", document.getString("itemType"))
        assertEquals("", document.getString("note"))
        assertEquals(emptyList<StampItem>(), repository.getAllStampItems(ownerId, noteId))
    }

    @Test
    fun getStampNoteSuggestions_returnsUniqueRecentNotes() = runBlocking {
        repository.saveStamp(ownerId, noteId, StampType.MEMO, "A", 1000L)
        repository.saveStamp(ownerId, noteId, StampType.MEMO, "B", 2000L)
        repository.saveStamp(ownerId, noteId, StampType.MEMO, "A", 3000L)
        repository.saveStamp(ownerId, noteId, StampType.MEMO, " ", 4000L)

        assertEquals(listOf("A", "B"), repository.getStampNoteSuggestions(ownerId, noteId, StampType.MEMO))
    }

    @Test
    fun getStampItemsSince_returnsOnlyNewerItems() = runBlocking<Unit> {
        repository.saveStamp(ownerId, noteId, StampType.FUN, "old", 100L)
        repository.saveStamp(ownerId, noteId, StampType.FUN, "new", 200L)

        assertEquals(listOf("new"), repository.getStampItemsSince(ownerId, noteId, 200L).map { it.note })
    }

    @Test
    fun saveStamp_doesNotOverwriteRecordAtTheSameTime() = runBlocking<Unit> {
        repository.saveStamp(ownerId, noteId, StampType.FUN, "first", 100L)
        repository.saveStamp(ownerId, noteId, StampType.FUN, "second", 100L)

        assertEquals(listOf("first", "second"), remoteNotes())
    }

    @Test
    fun updateStamp_overwritesRecordWhenTimeIsUnchanged() = runBlocking<Unit> {
        val original = StampItem(100L, StampType.FUN, "before")
        repository.saveStamps(ownerId, noteId, listOf(original))

        repository.updateStamp(ownerId, noteId, original, "after", 100L)

        assertEquals("after", repository.getStampItem(ownerId, noteId, 100L)?.note)
        assertEquals(listOf("after"), remoteNotes())
    }

    @Test
    fun updateStamp_movesRecordWithoutOverwritingAnother() = runBlocking<Unit> {
        val original = StampItem(100L, StampType.FUN, "before")
        repository.saveStamps(ownerId, noteId, listOf(original, StampItem(200L, StampType.MEMO, "another")))

        repository.updateStamp(ownerId, noteId, original, "after", 200L)

        assertNull(repository.getStampItem(ownerId, noteId, 100L))
        assertEquals("after", repository.getStampItem(ownerId, noteId, 201L)?.note)
        assertEquals("deleted", readRemote(100L).getString("itemType"))
        assertEquals(listOf("another", "after"), remoteNotes())
    }

    @Test
    fun saveStamps_bulkSavesData() = runBlocking {
        repository.saveStamps(
            ownerId,
            noteId,
            listOf(StampItem(200L, StampType.FUN, "Fun 2"), StampItem(100L, StampType.FUN, "Fun 1")),
        )

        assertEquals(listOf("Fun 1", "Fun 2"), remoteNotes())
    }

    private suspend fun allNotes() = repository.getAllStampItems(ownerId, noteId).map { it.note }

    @Test
    fun getAllStampItems_includesChangesOfOtherDevices() = runBlocking {
        writeRemote(millis(2), "second")
        writeRemote(millis(1), "first")
        assertEquals(listOf("first", "second"), allNotes())

        writeRemote(millis(3), "third")
        writeRemote(millis(1), "", itemType = "deleted")

        assertEquals(listOf("second", "third"), allNotes())
    }

    @Test
    fun getAllStampItems_readsOnlyChangesAfterFirstSync() = runBlocking {
        writeRemote(millis(1), "first")
        assertEquals(listOf("first"), allNotes())

        // 差分の条件に合わない記録が含まれなければ、全件を読み直していない
        writeRemote(millis(2), "without updatedAt", updatedAt = false)

        assertEquals(listOf("first"), allNotes())
    }

    @Test
    fun getAllStampItems_failsWhenOffline() = runBlocking {
        emulatorRule.db.waitForPendingWrites().await()
        emulatorRule.db.disableNetwork().await()
        try {
            val result = runCatching { repository.getAllStampItems(ownerId, noteId) }
            assertTrue(result.exceptionOrNull() is ServerUnavailableException)

            repository.saveStamp(ownerId, noteId, StampType.MEMO, "unsent", millis(1))
            val resultWithUnsent = runCatching { repository.getAllStampItems(ownerId, noteId) }
            assertTrue(resultWithUnsent.exceptionOrNull() is ServerUnavailableException)
        } finally {
            emulatorRule.db.enableNetwork().await()
        }
    }
}
