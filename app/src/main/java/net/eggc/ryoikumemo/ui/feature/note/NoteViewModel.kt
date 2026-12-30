package net.eggc.ryoikumemo.ui.feature.note

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import net.eggc.ryoikumemo.data.AuthRepository
import net.eggc.ryoikumemo.data.Note
import net.eggc.ryoikumemo.data.NoteRepository
import net.eggc.ryoikumemo.data.NoteSession
import net.eggc.ryoikumemo.data.SharedNoteInfo
import net.eggc.ryoikumemo.ui.WhileUiSubscribed
import net.eggc.ryoikumemo.ui.launchCatching

/** 参加中のノート。[info] が null なら参照できない */
data class SubscribedNote(val sharedId: String, val info: SharedNoteInfo?)

data class NoteUiState(
    val notes: List<Note> = emptyList(),
    val subscribedNotes: List<SubscribedNote> = emptyList(),
    val currentNoteId: String? = null,
    val canShare: Boolean = false,
)

sealed interface NoteEvent {
    data object Selected : NoteEvent
    data class Failed(val message: String) : NoteEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class NoteViewModel(
    private val noteRepository: NoteRepository,
    private val noteSession: NoteSession,
    authRepository: AuthRepository,
) : ViewModel() {
    private val subscribedNotes = noteSession.subscribedNoteIds
        .mapLatest { ids ->
            coroutineScope { ids.map { async { SubscribedNote(it, findSharedNote(it)) } }.awaitAll() }
        }
        .onStart { emit(emptyList()) }

    val uiState: StateFlow<NoteUiState> = combine(
        noteSession.notes,
        subscribedNotes,
        noteSession.currentNote,
        authRepository.currentUser,
    ) { notes, subscribedNotes, currentNote, user ->
        NoteUiState(notes, subscribedNotes, currentNote?.id, canShare = user != null)
    }.stateIn(viewModelScope, WhileUiSubscribed, NoteUiState())

    private val _events = Channel<NoteEvent>(Channel.BUFFERED)
    val events: Flow<NoteEvent> = _events.receiveAsFlow()

    init {
        // この画面を開いている間は、選択中のノートの名前の変更や削除にも追従する
        viewModelScope.launch {
            combine(noteSession.notes, noteSession.subscribedNoteIds, ::Pair)
                .collect { noteSession.ensureCurrentNoteAvailable() }
        }
    }

    private suspend fun findSharedNote(sharedId: String): SharedNoteInfo? = try {
        noteRepository.getNoteBySharedId(sharedId)
    } catch (e: FirebaseFirestoreException) {
        Log.e("NoteViewModel", "failed to read a shared note", e)
        null
    }

    fun select(note: Note) = process("ノートを切り替えられませんでした") {
        noteSession.select(note)
        _events.send(NoteEvent.Selected)
    }

    fun create(name: String, sharedId: String?) = process("ノートの作成に失敗しました") {
        noteRepository.createNote(name, sharedId)
    }

    fun update(note: Note) = process("ノートの更新に失敗しました") { noteRepository.updateNote(note) }

    fun delete(note: Note) = process("ノートの削除に失敗しました") { noteRepository.deleteNote(note.id) }

    fun subscribe(sharedId: String) = process("共同編集に参加できませんでした") {
        noteRepository.subscribeToSharedNote(sharedId)
    }

    fun unsubscribe(sharedId: String) = process("共同編集を停止できませんでした") {
        noteRepository.unsubscribeFromSharedNote(sharedId)
    }

    private fun process(failureMessage: String, block: suspend () -> Unit) {
        launchCatching(onFailure = { _events.send(NoteEvent.Failed(failureMessage)) }, block = block)
    }
}
