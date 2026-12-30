package net.eggc.ryoikumemo.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import net.eggc.ryoikumemo.data.AppPreferences
import net.eggc.ryoikumemo.data.FirestoreMemoRepository
import net.eggc.ryoikumemo.data.FirestoreNoteRepository
import net.eggc.ryoikumemo.data.FirestoreTimelineDataSource
import net.eggc.ryoikumemo.data.FirestoreTaskRepository
import net.eggc.ryoikumemo.data.MemoRepository
import net.eggc.ryoikumemo.data.SyncedTimelineRepository
import net.eggc.ryoikumemo.data.Note
import net.eggc.ryoikumemo.data.NoteRepository
import net.eggc.ryoikumemo.data.TimelineRepository
import net.eggc.ryoikumemo.data.TaskRepository
import net.eggc.ryoikumemo.data.StampItem
import net.eggc.ryoikumemo.data.StampType
import net.eggc.ryoikumemo.data.local.RyoikuMemoDatabase
import net.eggc.ryoikumemo.data.local.TimelineLocalDataSource
import java.time.LocalDate
import java.util.Stack

class MainViewModel(context: Context) : ViewModel() {
    private val appPreferences = AppPreferences(context)
    private val localDb = RyoikuMemoDatabase.getInstance(context)

    private val _currentUser = MutableStateFlow(Firebase.auth.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _noteRepository = MutableStateFlow<NoteRepository>(createNoteRepository())
    val noteRepository: StateFlow<NoteRepository> = _noteRepository.asStateFlow()

    private val _timelineRepository = MutableStateFlow<TimelineRepository>(createTimelineRepository())
    val timelineRepository: StateFlow<TimelineRepository> = _timelineRepository.asStateFlow()

    private val _taskRepository = MutableStateFlow<TaskRepository>(createTaskRepository())
    val taskRepository: StateFlow<TaskRepository> = _taskRepository.asStateFlow()

    private val _memoRepository = MutableStateFlow<MemoRepository>(createMemoRepository())
    val memoRepository: StateFlow<MemoRepository> = _memoRepository.asStateFlow()

    private val _currentNote = MutableStateFlow<Note?>(null)
    val currentNote: StateFlow<Note?> = _currentNote.asStateFlow()

    private val _allNotes = MutableStateFlow<List<Note>>(emptyList())
    val allNotes: StateFlow<List<Note>> = _allNotes.asStateFlow()

    private val _subscribedNoteIds = MutableStateFlow<List<String>>(emptyList())
    val subscribedNoteIds: StateFlow<List<String>> = _subscribedNoteIds.asStateFlow()

    private val _selectedMonth = MutableStateFlow(LocalDate.now())
    val selectedMonth: StateFlow<LocalDate> = _selectedMonth.asStateFlow()

    private val _currentDestination = MutableStateFlow(AppDestinations.TIMELINE)
    val currentDestination: StateFlow<AppDestinations> = _currentDestination.asStateFlow()

    private val navigationHistory = Stack<AppDestinations>()

    private val _editingStamp = MutableStateFlow<StampItem?>(null)
    val editingStamp: StateFlow<StampItem?> = _editingStamp.asStateFlow()

    private val _isEditingExisting = MutableStateFlow(false)
    val isEditingExisting: StateFlow<Boolean> = _isEditingExisting.asStateFlow()

    private val _isCopyingStamp = MutableStateFlow(false)
    val isCopyingStamp: StateFlow<Boolean> = _isCopyingStamp.asStateFlow()

    private val leaveGuard = LeaveGuard()
    val isConfirmingDiscard: StateFlow<Boolean> = leaveGuard.isConfirming

    private val authStateListener = FirebaseAuth.AuthStateListener { auth ->
        val user = auth.currentUser
        if (_currentUser.value?.uid != user?.uid) {
            _currentUser.value = user
            _noteRepository.value = createNoteRepository()
            _timelineRepository.value = createTimelineRepository()
            _taskRepository.value = createTaskRepository()
            _memoRepository.value = createMemoRepository()
        }
    }

    init {
        // Auth 状態の監視
        Firebase.auth.addAuthStateListener(authStateListener)
        viewModelScope.launch {
            _noteRepository.collectLatest { repo ->
                if (_currentUser.value == null) {
                    _allNotes.value = emptyList()
                    _subscribedNoteIds.value = emptyList()
                } else {
                    observeNotes(repo)
                }
            }
        }
    }

    private fun createNoteRepository(): NoteRepository {
        return FirestoreNoteRepository(Firebase.firestore, Firebase.auth)
    }

    private fun createTimelineRepository(): TimelineRepository {
        val remote = FirestoreTimelineDataSource(Firebase.firestore, Firebase.auth)
        val local = TimelineLocalDataSource(localDb.timelineStampDao(), localDb.timelineCursorDao())
        return SyncedTimelineRepository(remote, local, viewModelScope)
    }

    private fun createMemoRepository(): MemoRepository {
        return FirestoreMemoRepository(Firebase.firestore)
    }

    private fun createTaskRepository(): TaskRepository {
        return FirestoreTaskRepository(Firebase.firestore)
    }

    private suspend fun observeNotes(repo: NoteRepository) {
        var isSelected = false
        val isNoteScreen = _currentDestination.map { it == AppDestinations.NOTE }.distinctUntilChanged()

        combine(repo.getNotesFlow(), repo.getSubscribedNoteIdsFlow(), isNoteScreen, ::Triple)
            .collect { (ownNotes, subscribedIds, isNoteScreenOpen) ->
                _allNotes.value = ownNotes
                _subscribedNoteIds.value = subscribedIds
                // 記録の入力中にノートが切り替わらないよう、起動時とノート画面でだけ選び直す
                if (!isSelected || isNoteScreenOpen) {
                    isSelected = selectAvailableNote(repo, ownNotes, subscribedIds) || isSelected
                }
            }
    }

    /** 選択中のノートが使えなければ別のノートに切り替える。確認できなかったときは false を返す */
    private suspend fun selectAvailableNote(
        repo: NoteRepository,
        ownNotes: List<Note>,
        subscribedIds: List<String>
    ): Boolean {
        val note = findSelectableNote(appPreferences.getLastSelectedNote(), ownNotes, subscribedIds)
            ?: try {
                // 購読の値は古いキャッシュやエラー時の空リストのことがあるので、切り替える前に取り直す
                val latestNotes = repo.getNotes()
                val latestIds = repo.getSubscribedNoteIds()
                findSelectableNote(appPreferences.getLastSelectedNote(), latestNotes, latestIds)
                    ?: latestNotes.firstOrNull()
                    ?: repo.createNote("ノート1")
            } catch (e: FirebaseFirestoreException) {
                Log.e("MainViewModel", "selectAvailableNote error", e)
                return false
            }
        updateCurrentNote(note)
        return true
    }

    fun selectNote(note: Note) {
        _currentNote.value = note
        appPreferences.saveLastSelectedNote(note)
        navigateTo(AppDestinations.TIMELINE)
    }

    fun updateCurrentNote(note: Note) {
        _currentNote.value = note
        appPreferences.saveLastSelectedNote(note)
    }

    fun setMonth(month: LocalDate) {
        _selectedMonth.value = month
    }

    override fun onCleared() {
        Firebase.auth.removeAuthStateListener(authStateListener)
    }

    fun navigateTo(destination: AppDestinations) {
        if (_currentDestination.value == destination) return
        leaveGuard.request {
            // 編集画面は内容を破棄して離れるので、戻る先に残さない
            if (_currentDestination.value != AppDestinations.EDIT_STAMP) {
                navigationHistory.push(_currentDestination.value)
            }
            showDestination(destination)
        }
    }

    fun popBackStack() {
        leaveGuard.request {
            if (navigationHistory.isNotEmpty()) {
                showDestination(navigationHistory.pop())
            }
        }
    }

    private fun showDestination(destination: AppDestinations) {
        _currentDestination.value = destination
        if (destination != AppDestinations.EDIT_STAMP) {
            _editingStamp.value = null
            _isCopyingStamp.value = false
        }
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

    fun setEditingStamp(stamp: StampItem?) {
        _editingStamp.value = stamp
        _isEditingExisting.value = stamp != null
        _isCopyingStamp.value = false
    }

    fun startAddingStamp(type: StampType, note: String = "", timestamp: Long = System.currentTimeMillis()) {
        _editingStamp.value = StampItem(timestamp, type, note)
        _isEditingExisting.value = false
        _isCopyingStamp.value = false
        navigateTo(AppDestinations.EDIT_STAMP)
    }

    fun setEditingStampById(stampId: Long) {
        val note = _currentNote.value ?: return
        val timelineRepo = _timelineRepository.value
        viewModelScope.launch {
            val item = timelineRepo.getStampItem(note.ownerId, note.id, stampId)
            _editingStamp.value = item
            _isEditingExisting.value = item != null
            _isCopyingStamp.value = false
            if (item != null) {
                navigateTo(AppDestinations.EDIT_STAMP)
            }
        }
    }

    fun startCopyingStampById(stampId: Long) {
        val note = _currentNote.value ?: return
        val timelineRepo = _timelineRepository.value
        viewModelScope.launch {
            val item = timelineRepo.getStampItem(note.ownerId, note.id, stampId)
            _editingStamp.value = item
            _isEditingExisting.value = false
            _isCopyingStamp.value = item != null
            if (item != null) {
                navigateTo(AppDestinations.EDIT_STAMP)
            }
        }
    }

    fun saveStamp(timestamp: Long, noteText: String) {
        val currentStamp = _editingStamp.value ?: return
        val note = _currentNote.value ?: return
        val timelineRepo = _timelineRepository.value

        viewModelScope.launch {
            if (_isEditingExisting.value) {
                timelineRepo.updateStamp(note.ownerId, note.id, currentStamp, noteText, timestamp)
            } else {
                timelineRepo.saveStamp(note.ownerId, note.id, currentStamp.type, noteText, timestamp)
            }
            leaveGuard.hasUnsavedChanges = false
            _editingStamp.value = null
            _isCopyingStamp.value = false
            _currentDestination.value = AppDestinations.TIMELINE
            navigationHistory.clear() // 保存後は履歴をクリアしてタイムラインを起点にする
        }
    }

    @Deprecated("Use saveStamp instead", ReplaceWith("saveStamp(timestamp, noteText)"))
    fun saveEditedStamp(timestamp: Long, noteText: String) {
        saveStamp(timestamp, noteText)
    }
}
