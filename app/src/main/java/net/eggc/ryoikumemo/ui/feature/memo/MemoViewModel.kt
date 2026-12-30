package net.eggc.ryoikumemo.ui.feature.memo

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import net.eggc.ryoikumemo.data.Memo
import net.eggc.ryoikumemo.data.MemoRepository
import net.eggc.ryoikumemo.data.Note
import net.eggc.ryoikumemo.ui.WhileUiSubscribed
import net.eggc.ryoikumemo.ui.flatMapNote

private const val KEY_OPENED_ID = "openedId"
private const val KEY_IS_EDITING = "isEditing"

data class MemoUiState(
    /** 読み込み中は null */
    val memos: List<Memo>? = null,
    val opened: Memo? = null,
    val isEditing: Boolean = false,
)

class MemoViewModel(
    private val savedState: SavedStateHandle,
    private val memoRepository: MemoRepository,
    private val currentNote: StateFlow<Note?>,
) : ViewModel() {
    val uiState: StateFlow<MemoUiState> = combine(
        currentNote.flatMapNote { memoRepository.getMemosFlow(it.ownerId, it.id) },
        savedState.getStateFlow<String?>(KEY_OPENED_ID, null),
        savedState.getStateFlow(KEY_IS_EDITING, false),
    ) { memos, openedId, isEditing ->
        MemoUiState(memos, memos?.firstOrNull { it.id == openedId }, isEditing)
    }.stateIn(viewModelScope, WhileUiSubscribed, MemoUiState())

    fun open(memo: Memo) {
        savedState[KEY_OPENED_ID] = memo.id
    }

    fun close() {
        savedState[KEY_OPENED_ID] = null
    }

    fun startAdding() {
        close()
        startEditing()
    }

    fun startEditing() {
        savedState[KEY_IS_EDITING] = true
    }

    fun finishEditing() {
        savedState[KEY_IS_EDITING] = false
    }

    fun save(title: String, body: String) {
        val note = currentNote.value ?: return
        savedState[KEY_OPENED_ID] =
            memoRepository.saveMemo(note.ownerId, note.id, savedState[KEY_OPENED_ID], title, body)
        finishEditing()
    }

    fun delete(memo: Memo) {
        val note = currentNote.value ?: return
        close()
        memoRepository.deleteMemo(note.ownerId, note.id, memo.id)
    }
}
