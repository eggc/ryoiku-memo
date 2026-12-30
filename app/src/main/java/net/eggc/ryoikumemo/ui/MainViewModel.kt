package net.eggc.ryoikumemo.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import net.eggc.ryoikumemo.data.AuthRepository
import net.eggc.ryoikumemo.data.Note
import net.eggc.ryoikumemo.data.NoteSession
import net.eggc.ryoikumemo.data.User
import java.time.LocalDate

sealed interface NavigationCommand {
    /** [discardsCurrent] が true なら、今の画面を戻る先に残さない */
    data class To(val route: String, val discardsCurrent: Boolean) : NavigationCommand
    data object Back : NavigationCommand
}

/** 複数の画面で共有する状態と、画面を離れるときの確認を扱う */
class MainViewModel(authRepository: AuthRepository, noteSession: NoteSession) : ViewModel() {
    val currentUser: StateFlow<User?> = authRepository.currentUser
    val currentNote: StateFlow<Note?> = noteSession.currentNote

    private val _selectedMonth = MutableStateFlow(LocalDate.now())
    val selectedMonth: StateFlow<LocalDate> = _selectedMonth.asStateFlow()

    private val leaveGuard = LeaveGuard()
    val isConfirmingDiscard: StateFlow<Boolean> = leaveGuard.isConfirming

    private val _navigation = Channel<NavigationCommand>(Channel.BUFFERED)

    /** 画面の回転で NavController が作り直されるので、操作は値で渡して画面側で実行する */
    val navigation: Flow<NavigationCommand> = _navigation.receiveAsFlow()

    init {
        viewModelScope.launch { noteSession.observe() }
    }

    fun setMonth(month: LocalDate) {
        _selectedMonth.value = month
    }

    fun navigateTo(route: String) {
        val command = NavigationCommand.To(route, discardsCurrent = leaveGuard.hasUnsavedChanges)
        leaveGuard.request { _navigation.trySend(command) }
    }

    fun navigateBack() {
        leaveGuard.request { _navigation.trySend(NavigationCommand.Back) }
    }

    /** 画面の中の移動でも、未保存の変更を捨てる前に確認する */
    fun requestLeave(action: () -> Unit) {
        leaveGuard.request(action)
    }

    fun setUnsavedChanges(hasUnsavedChanges: Boolean) {
        leaveGuard.hasUnsavedChanges = hasUnsavedChanges
    }

    fun discardChanges() {
        leaveGuard.discard()
    }

    fun keepEditing() {
        leaveGuard.keepEditing()
    }
}
