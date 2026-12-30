package net.eggc.ryoikumemo.ui.feature.stamp

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import net.eggc.ryoikumemo.data.Note
import net.eggc.ryoikumemo.data.StampItem
import net.eggc.ryoikumemo.data.StampType
import net.eggc.ryoikumemo.data.TimelineRepository
import net.eggc.ryoikumemo.ui.launchCatching

private const val SUGGESTION_COUNT = 5

/** 何をするために編集画面を開いたか */
sealed interface StampEditTarget {
    data class Add(val type: StampType, val note: String, val timestamp: Long) : StampEditTarget
    data class Edit(val timestamp: Long) : StampEditTarget
    data class Copy(val timestamp: Long) : StampEditTarget
}

data class StampEditUiState(
    /** 編集前の内容。読み込み中は null */
    val stamp: StampItem? = null,
    val isCopying: Boolean = false,
    val suggestions: List<String> = emptyList(),
)

sealed interface StampEditEvent {
    data class Saved(val message: String) : StampEditEvent
    data object NotFound : StampEditEvent
    data class Failed(val message: String) : StampEditEvent
}

class StampEditViewModel(
    private val target: StampEditTarget,
    private val timelineRepository: TimelineRepository,
    private val currentNote: StateFlow<Note?>,
) : ViewModel() {
    private val _uiState = MutableStateFlow(StampEditUiState(isCopying = target is StampEditTarget.Copy))
    val uiState: StateFlow<StampEditUiState> = _uiState.asStateFlow()

    private val _events = Channel<StampEditEvent>(Channel.BUFFERED)
    val events: Flow<StampEditEvent> = _events.receiveAsFlow()

    private var note: Note? = null
    private var isSaving = false

    init {
        launchCatching(onFailure = { _events.send(StampEditEvent.NotFound) }) { load() }
    }

    private suspend fun load() {
        // 入力中に選択中のノートが変わっても、開いたときのノートに保存する
        val note = currentNote.filterNotNull().first().also { note = it }
        val stamp = when (target) {
            is StampEditTarget.Add -> StampItem(target.timestamp, target.type, target.note)
            is StampEditTarget.Edit -> timelineRepository.getStampItem(note.ownerId, note.id, target.timestamp)
            is StampEditTarget.Copy -> timelineRepository.getStampItem(note.ownerId, note.id, target.timestamp)
        }
        if (stamp == null) {
            _events.send(StampEditEvent.NotFound)
            return
        }
        _uiState.update { it.copy(stamp = stamp) }

        if (stamp.type != StampType.MEMO) {
            val suggestions = timelineRepository.getStampNoteSuggestions(note.ownerId, note.id, stamp.type)
            _uiState.update { it.copy(suggestions = suggestions.take(SUGGESTION_COUNT)) }
        }
    }

    fun save(timestamp: Long, text: String) {
        val note = note ?: return
        val stamp = _uiState.value.stamp ?: return
        if (isSaving) return
        isSaving = true

        launchCatching(
            onFailure = {
                isSaving = false
                _events.send(StampEditEvent.Failed("保存に失敗しました"))
            }
        ) {
            if (target is StampEditTarget.Edit) {
                timelineRepository.updateStamp(note.ownerId, note.id, stamp, text, timestamp)
            } else {
                timelineRepository.saveStamp(note.ownerId, note.id, stamp.type, text, timestamp)
            }
            val message = if (target is StampEditTarget.Copy) "コピーを作成しました" else "保存しました"
            _events.send(StampEditEvent.Saved(message))
        }
    }
}
