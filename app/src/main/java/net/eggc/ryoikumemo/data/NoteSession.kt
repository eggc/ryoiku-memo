package net.eggc.ryoikumemo.data

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val TAG = "NoteSession"

/** ログイン中の利用者が使えるノートと、選択中のノート。全画面で共有する */
class NoteSession(
    private val authRepository: AuthRepository,
    private val noteRepository: NoteRepository,
    private val appPreferences: AppPreferences,
) {
    private val _currentNote = MutableStateFlow<Note?>(null)
    val currentNote: StateFlow<Note?> = _currentNote.asStateFlow()

    private val _notes = MutableStateFlow<List<Note>>(emptyList())
    val notes: StateFlow<List<Note>> = _notes.asStateFlow()

    private val _subscribedNoteIds = MutableStateFlow<List<String>>(emptyList())
    val subscribedNoteIds: StateFlow<List<String>> = _subscribedNoteIds.asStateFlow()

    private var loadedUserId: String? = null
    private val selectionMutex = Mutex()

    /** 呼び出し元が動いている間だけ、ノート一覧を購読する */
    suspend fun observe() {
        authRepository.currentUser.map { it?.id }.distinctUntilChanged().collectLatest { userId ->
            if (userId != loadedUserId) {
                _currentNote.value = null
                _notes.value = emptyList()
                _subscribedNoteIds.value = emptyList()
                loadedUserId = userId
            }
            if (userId == null) return@collectLatest

            // 記録の入力中にノートが切り替わらないよう、ここで選ぶのは最初の1回だけにする
            var isSelected = false
            combine(noteRepository.getNotesFlow(), noteRepository.getSubscribedNoteIdsFlow(), ::Pair)
                .collect { (notes, subscribedIds) ->
                    _notes.value = notes
                    _subscribedNoteIds.value = subscribedIds
                    if (!isSelected) isSelected = ensureCurrentNoteAvailable()
                }
        }
    }

    suspend fun select(note: Note) {
        _currentNote.value = note
        appPreferences.saveLastSelectedNote(note)
    }

    /** 選択中のノートが使えなければ別のノートに切り替える。確認できなかったときは false を返す */
    suspend fun ensureCurrentNoteAvailable(): Boolean = selectionMutex.withLock {
        val note = findSelectableNote(selectedNote(), _notes.value, _subscribedNoteIds.value)
            ?: try {
                // 購読の値は古いキャッシュやエラー時の空リストのことがあるので、切り替える前に取り直す
                val latestNotes = noteRepository.getNotes()
                val latestIds = noteRepository.getSubscribedNoteIds()
                findSelectableNote(selectedNote(), latestNotes, latestIds)
                    ?: latestNotes.firstOrNull()
                    ?: noteRepository.createNote("ノート1")
            } catch (e: FirebaseFirestoreException) {
                Log.e(TAG, "failed to select a note", e)
                return false
            }
        select(note)
        true
    }

    private suspend fun selectedNote(): Note? = _currentNote.value ?: appPreferences.lastSelectedNote.first()
}
