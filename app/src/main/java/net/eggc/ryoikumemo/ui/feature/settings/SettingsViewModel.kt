package net.eggc.ryoikumemo.ui.feature.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import net.eggc.ryoikumemo.data.AuthRepository
import net.eggc.ryoikumemo.data.Note
import net.eggc.ryoikumemo.data.User
import net.eggc.ryoikumemo.ui.WhileUiSubscribed

data class SettingsUiState(
    val user: User? = null,
    val notes: List<Note> = emptyList(),
)

class SettingsViewModel(
    private val authRepository: AuthRepository,
    notes: StateFlow<List<Note>>,
    private val exportCsv: suspend (Uri, Note) -> Result<Unit>,
    private val importCsv: suspend (Uri, Note) -> Result<Int>,
    private val importSwitchBotCsv: suspend (Uri, Note) -> Result<Int>,
) : ViewModel() {
    val uiState: StateFlow<SettingsUiState> = combine(authRepository.currentUser, notes, ::SettingsUiState)
        .stateIn(viewModelScope, WhileUiSubscribed, SettingsUiState(authRepository.currentUser.value, notes.value))

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    /** ファイルを選ぶ画面から戻るまで、対象のノートを覚えておく */
    private var selectedNote: Note? = null

    fun selectNote(note: Note) {
        selectedNote = note
    }

    /** [uri] が null なら、ファイルを選ばずに戻ってきている */
    fun exportTo(uri: Uri?) = withSelectedNote(uri) { selectedUri, note ->
        exportCsv(selectedUri, note).map { "エクスポートが完了しました" }
    }

    fun importFrom(uri: Uri?) = withSelectedNote(uri) { selectedUri, note ->
        importCsv(selectedUri, note).map { count -> "${count}件のデータをインポートしました" }
    }

    fun importSwitchBotFrom(uri: Uri?) = withSelectedNote(uri) { selectedUri, note ->
        importSwitchBotCsv(selectedUri, note).map { days -> "${days}日分の室温・湿度をインポートしました" }
    }

    private fun withSelectedNote(uri: Uri?, block: suspend (Uri, Note) -> Result<String>) {
        val note = selectedNote
        selectedNote = null
        if (uri == null || note == null) return
        viewModelScope.launch {
            _messages.send(block(uri, note).getOrElse { "エラーが発生しました: ${it.message}" })
        }
    }

    fun signOut() = authRepository.signOut()
}
