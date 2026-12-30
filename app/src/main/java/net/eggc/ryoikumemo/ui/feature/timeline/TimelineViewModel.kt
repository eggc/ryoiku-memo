package net.eggc.ryoikumemo.ui.feature.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import net.eggc.ryoikumemo.data.AppPreferences
import net.eggc.ryoikumemo.data.Note
import net.eggc.ryoikumemo.data.StampType
import net.eggc.ryoikumemo.data.TimelineItem
import net.eggc.ryoikumemo.data.TimelineRepository
import net.eggc.ryoikumemo.ui.WhileUiSubscribed
import net.eggc.ryoikumemo.ui.flatMapNote
import net.eggc.ryoikumemo.ui.launchCatching
import java.time.LocalDate

data class TimelineUiState(
    /** 絞り込みに出す種類。読み込み中は空 */
    val filterTypes: List<StampType> = emptyList(),
)

class TimelineViewModel(
    private val timelineRepository: TimelineRepository,
    appPreferences: AppPreferences,
    private val currentNote: StateFlow<Note?>,
) : ViewModel() {
    val uiState: StateFlow<TimelineUiState> = appPreferences.hiddenStampTypes
        .map { hidden -> TimelineUiState(StampType.entries.filter { it.name !in hidden }) }
        .stateIn(viewModelScope, WhileUiSubscribed, TimelineUiState())

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    /** 複数の月を同時に表示するので、月ごとに渡す。読み込み中は null */
    fun monthItems(month: LocalDate): Flow<List<TimelineItem>?> =
        currentNote.flatMapNote { timelineRepository.getTimelineItemsForMonthFlow(it.ownerId, it.id, month) }

    fun delete(item: TimelineItem) {
        val note = currentNote.value ?: return
        launchCatching(onFailure = { _messages.send("データの削除に失敗しました") }) {
            timelineRepository.deleteTimelineItem(note.ownerId, note.id, item)
            _messages.send("削除しました")
        }
    }
}
