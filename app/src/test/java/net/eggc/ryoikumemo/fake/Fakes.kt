package net.eggc.ryoikumemo.fake

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import net.eggc.ryoikumemo.data.AppPreferences
import net.eggc.ryoikumemo.data.AuthRepository
import net.eggc.ryoikumemo.data.Memo
import net.eggc.ryoikumemo.data.MemoRepository
import net.eggc.ryoikumemo.data.Note
import net.eggc.ryoikumemo.data.NoteRepository
import net.eggc.ryoikumemo.data.RoomClimateDay
import net.eggc.ryoikumemo.data.RoomClimateRepository
import net.eggc.ryoikumemo.data.SharedNoteInfo
import net.eggc.ryoikumemo.data.StampItem
import net.eggc.ryoikumemo.data.StampType
import net.eggc.ryoikumemo.data.Task
import net.eggc.ryoikumemo.data.TaskRepository
import net.eggc.ryoikumemo.data.TimelineItem
import net.eggc.ryoikumemo.data.TimelineRepository
import net.eggc.ryoikumemo.data.User
import java.io.IOException
import java.time.LocalDate

fun note(id: String, name: String = id) = Note(id = id, name = name, ownerId = "me")

class FakeAuthRepository(userId: String? = "me") : AuthRepository {
    override val currentUser = MutableStateFlow(userId?.let(::user))

    override fun signOut() {
        currentUser.value = null
    }

    companion object {
        fun user(id: String) = User(id, isAnonymous = true, displayName = null, email = null, photoUrl = null)
    }
}

class FakeAppPreferences : AppPreferences {
    override val hiddenStampTypes = MutableStateFlow(emptySet<String>())
    override val hiddenShortcutSections = MutableStateFlow(emptySet<String>())
    override val graphStampTypes = MutableStateFlow<Set<String>?>(null)
    override val graphRoomMetric = MutableStateFlow<String?>(null)
    override val lastSelectedNote = MutableStateFlow<Note?>(null)

    override suspend fun saveHiddenStampTypes(hiddenStampTypes: Set<String>) {
        this.hiddenStampTypes.value = hiddenStampTypes
    }

    override suspend fun saveHiddenShortcutSections(hiddenSections: Set<String>) {
        hiddenShortcutSections.value = hiddenSections
    }

    override suspend fun saveGraphStampTypes(stampTypes: Set<String>) {
        graphStampTypes.value = stampTypes
    }

    override suspend fun saveGraphRoomMetric(metric: String?) {
        graphRoomMetric.value = metric
    }

    override suspend fun saveLastSelectedNote(note: Note) {
        lastSelectedNote.value = note
    }
}

/** [observed] は購読で届く値、[server] は取り直したときの値 */
class FakeNoteRepository(vararg notes: Note) : NoteRepository {
    val server = MutableStateFlow(notes.toList())
    val observed = MutableStateFlow(notes.toList())
    val subscribedIds = MutableStateFlow(emptyList<String>())
    val sharedNotes = mutableMapOf<String, SharedNoteInfo>()
    var fetchCount = 0

    override fun getNotesFlow(): Flow<List<Note>> = observed
    override suspend fun getNotes(): List<Note> = server.value.also { fetchCount += 1 }

    override suspend fun createNote(name: String, sharedId: String?): Note =
        Note(id = name, name = name, sharedId = sharedId, ownerId = "me").also { set(server.value + it) }

    override suspend fun updateNote(note: Note) = set(server.value.map { if (it.id == note.id) note else it })
    override suspend fun deleteNote(noteId: String) = set(server.value.filterNot { it.id == noteId })
    override suspend fun subscribeToSharedNote(sharedId: String) = subscribedIds.update { it + sharedId }
    override suspend fun unsubscribeFromSharedNote(sharedId: String) = subscribedIds.update { it - sharedId }
    override fun getSubscribedNoteIdsFlow(): Flow<List<String>> = subscribedIds
    override suspend fun getSubscribedNoteIds(): List<String> = subscribedIds.value
    override suspend fun getNoteBySharedId(sharedId: String): SharedNoteInfo? = sharedNotes[sharedId]

    fun set(notes: List<Note>) {
        server.value = notes
        observed.value = notes
    }
}

class FakeTimelineRepository : TimelineRepository {
    val stamps = MutableStateFlow(emptyMap<String, List<StampItem>>())
    var isFailing = false

    private fun of(noteId: String) = stamps.value[noteId].orEmpty()

    private fun edit(noteId: String, block: (List<StampItem>) -> List<StampItem>) {
        if (isFailing) throw IOException("failed")
        stamps.update { it + (noteId to block(it[noteId].orEmpty())) }
    }

    override fun getTimelineItemsForMonthFlow(ownerId: String, noteId: String, dateInMonth: LocalDate): Flow<List<TimelineItem>> =
        stamps.map { it[noteId].orEmpty() }

    override suspend fun getAllStampItems(ownerId: String, noteId: String) = of(noteId)
    override suspend fun getStampItemsSince(ownerId: String, noteId: String, fromTimestamp: Long) =
        of(noteId).filter { it.timestamp >= fromTimestamp }

    override suspend fun getStampItem(ownerId: String, noteId: String, timestamp: Long) =
        of(noteId).find { it.timestamp == timestamp }

    override suspend fun getStampNoteSuggestions(ownerId: String, noteId: String, type: StampType) =
        of(noteId).filter { it.type == type }.map { it.note }.distinct()

    override suspend fun saveStamp(ownerId: String, noteId: String, stampType: StampType, note: String, timestamp: Long) =
        edit(noteId) { it + StampItem(timestamp, stampType, note) }

    override suspend fun updateStamp(ownerId: String, noteId: String, original: StampItem, note: String, timestamp: Long) =
        edit(noteId) { it - original + original.copy(note = note, timestamp = timestamp) }

    override suspend fun saveStamps(ownerId: String, noteId: String, stamps: List<StampItem>) = edit(noteId) { it + stamps }

    override suspend fun deleteTimelineItem(ownerId: String, noteId: String, item: TimelineItem) =
        edit(noteId) { it - (item as StampItem) }
}

class FakeRoomClimateRepository : RoomClimateRepository {
    val days = MutableStateFlow(emptyList<RoomClimateDay>())
    var subscriptionCount = 0

    override fun getMonthFlow(ownerId: String, noteId: String, month: LocalDate): Flow<List<RoomClimateDay>> =
        days.onStart { subscriptionCount += 1 }

    override suspend fun save(ownerId: String, noteId: String, days: List<RoomClimateDay>) = this.days.update { it + days }
}

class FakeTaskRepository : TaskRepository {
    val tasks = MutableStateFlow(emptyMap<String, List<Task>>())
    var isFailing = false

    private fun edit(noteId: String, block: (List<Task>) -> List<Task>) {
        if (isFailing) throw IOException("failed")
        tasks.update { it + (noteId to block(it[noteId].orEmpty())) }
    }

    override fun getTasksFlow(ownerId: String, noteId: String): Flow<List<Task>> = tasks.map { it[noteId].orEmpty() }

    override suspend fun createTask(ownerId: String, noteId: String, name: String): Task =
        Task(name, name, isCompleted = false, timestamp = 0L).also { task -> edit(noteId) { it + task } }

    override suspend fun updateTaskProgress(ownerId: String, noteId: String, taskId: String, isCompleted: Boolean) =
        edit(noteId) { list -> list.map { if (it.id == taskId) it.copy(isCompleted = isCompleted) else it } }

    override suspend fun deleteTask(ownerId: String, noteId: String, taskId: String) =
        edit(noteId) { list -> list.filterNot { it.id == taskId } }
}

class FakeMemoRepository : MemoRepository {
    val memos = MutableStateFlow(emptyList<Memo>())

    override fun getMemosFlow(ownerId: String, noteId: String): Flow<List<Memo>> = memos

    override fun saveMemo(ownerId: String, noteId: String, memoId: String?, title: String, body: String): String {
        val id = memoId ?: "memo${memos.value.size + 1}"
        memos.update { list -> list.filterNot { it.id == id } + Memo(id, title, body, updatedAt = 0L) }
        return id
    }

    override fun deleteMemo(ownerId: String, noteId: String, memoId: String) =
        memos.update { list -> list.filterNot { it.id == memoId } }
}
