package net.eggc.ryoikumemo.ui.feature.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import net.eggc.ryoikumemo.data.AppPreferences
import net.eggc.ryoikumemo.data.Note
import net.eggc.ryoikumemo.data.RoomClimateDay
import net.eggc.ryoikumemo.data.RoomClimateRepository
import net.eggc.ryoikumemo.data.StampType
import net.eggc.ryoikumemo.data.TimelineItem
import net.eggc.ryoikumemo.data.TimelineRepository
import net.eggc.ryoikumemo.ui.WhileUiSubscribed
import net.eggc.ryoikumemo.ui.feature.graph.RoomMetric
import net.eggc.ryoikumemo.ui.feature.graph.SLEEP_TYPES
import net.eggc.ryoikumemo.ui.flatMapNote
import net.eggc.ryoikumemo.ui.launchCatching
import java.io.File
import java.time.LocalDate

data class ReviewUiState(
    /** グラフに重ねられる種類。読み込み中は空 */
    val filterTypes: List<StampType> = emptyList(),
    val selectedTypes: Set<StampType> = emptySet(),
    /** グラフに重ねる室内環境。重ねなければ null */
    val roomMetric: RoomMetric? = null,
)

sealed interface ReviewEvent {
    data class PdfCreated(val file: File) : ReviewEvent
    data object PdfFailed : ReviewEvent
}

class ReviewViewModel(
    private val timelineRepository: TimelineRepository,
    private val roomClimateRepository: RoomClimateRepository,
    private val appPreferences: AppPreferences,
    private val currentNote: StateFlow<Note?>,
    private val createPdf: suspend (LocalDate, List<TimelineItem>, Set<StampType>) -> File,
) : ViewModel() {
    val uiState: StateFlow<ReviewUiState> =
        combine(
            appPreferences.hiddenStampTypes,
            appPreferences.graphStampTypes,
            appPreferences.graphRoomMetric,
        ) { hidden, saved, metric ->
            val filterTypes = StampType.entries.filter { it.name !in hidden && it !in SLEEP_TYPES }
            ReviewUiState(
                filterTypes = filterTypes,
                selectedTypes = filterTypes.filter { saved == null || it.name in saved }.toSet(),
                roomMetric = RoomMetric.entries.find { it.name == metric },
            )
        }.stateIn(viewModelScope, WhileUiSubscribed, ReviewUiState())

    private val _events = Channel<ReviewEvent>(Channel.BUFFERED)
    val events: Flow<ReviewEvent> = _events.receiveAsFlow()

    /** 複数の月を同時に表示するので、月ごとに渡す。読み込み中は null */
    fun monthItems(month: LocalDate): Flow<List<TimelineItem>?> =
        currentNote.flatMapNote { timelineRepository.getTimelineItemsForMonthFlow(it.ownerId, it.id, month) }

    /** 読み取りを減らすため、重ねる間だけ購読する。重ねないときと読み込み中は null */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun monthRoomClimate(month: LocalDate): Flow<List<RoomClimateDay>?> =
        appPreferences.graphRoomMetric.map { it != null }.distinctUntilChanged().flatMapLatest { isShown ->
            if (isShown) {
                currentNote.flatMapNote { roomClimateRepository.getMonthFlow(it.ownerId, it.id, month) }
            } else {
                flowOf(null)
            }
        }

    fun selectRoomMetric(metric: RoomMetric?) {
        viewModelScope.launch { appPreferences.saveGraphRoomMetric(metric?.name) }
    }

    fun selectTypes(types: Set<StampType>) {
        viewModelScope.launch { appPreferences.saveGraphStampTypes(types.map { it.name }.toSet()) }
    }

    fun sharePdf(month: LocalDate, types: Set<StampType>) {
        val note = currentNote.value ?: return
        launchCatching(onFailure = { _events.send(ReviewEvent.PdfFailed) }) {
            val items = timelineRepository.getTimelineItemsForMonthFlow(note.ownerId, note.id, month).first()
            _events.send(ReviewEvent.PdfCreated(createPdf(month, items, types)))
        }
    }
}
