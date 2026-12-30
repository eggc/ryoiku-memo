package net.eggc.ryoikumemo.ui.feature.stamp

import net.eggc.ryoikumemo.data.StampItem
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import net.eggc.ryoikumemo.data.AppPreferences
import net.eggc.ryoikumemo.data.Note
import net.eggc.ryoikumemo.data.StampType
import net.eggc.ryoikumemo.data.TimelineRepository
import net.eggc.ryoikumemo.ui.WhileUiSubscribed
import net.eggc.ryoikumemo.ui.flatMapNote
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

data class StampVisibility(val hiddenTypes: Set<String>, val hiddenSections: Set<String>)

data class StampAddUiState(
    /** 読み込み中は null。カスタマイズ中は保存前の内容 */
    val visibility: StampVisibility? = null,
    val isCustomizing: Boolean = false,
    val shortcuts: StampShortcuts = StampShortcuts(),
)

class StampAddViewModel(
    private val timelineRepository: TimelineRepository,
    private val appPreferences: AppPreferences,
    currentNote: StateFlow<Note?>,
) : ViewModel() {
    /** カスタマイズ中だけ値を持つ */
    private val draft = MutableStateFlow<StampVisibility?>(null)

    private val recentItems = currentNote.flatMapNote { note ->
        flow<List<StampItem>> {
            val from = LocalDate.now().minusDays(FREQUENT_DAYS)
                .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            emit(timelineRepository.getStampItemsSince(note.ownerId, note.id, from))
        }
    }

    val uiState: StateFlow<StampAddUiState> = combine(
        combine(appPreferences.hiddenStampTypes, appPreferences.hiddenShortcutSections, ::StampVisibility),
        draft,
        recentItems,
    ) { saved, draft, items ->
        StampAddUiState(
            visibility = draft ?: saved,
            isCustomizing = draft != null,
            shortcuts = buildStampShortcuts(items.orEmpty(), LocalDateTime.now(), saved.hiddenTypes),
        )
    }.stateIn(viewModelScope, WhileUiSubscribed, StampAddUiState())

    fun startCustomizing() {
        draft.value = uiState.value.visibility
    }

    fun setTypeVisible(type: StampType, isVisible: Boolean) = draft.update {
        it?.copy(hiddenTypes = if (isVisible) it.hiddenTypes - type.name else it.hiddenTypes + type.name)
    }

    fun setHiddenSections(hiddenSections: Set<String>) = draft.update {
        it?.copy(hiddenSections = hiddenSections)
    }

    fun finishCustomizing() {
        val visibility = draft.value ?: return
        viewModelScope.launch {
            appPreferences.saveHiddenStampTypes(visibility.hiddenTypes)
            appPreferences.saveHiddenShortcutSections(visibility.hiddenSections)
            draft.value = null
        }
    }
}
