package net.eggc.ryoikumemo.ui.feature.task

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import net.eggc.ryoikumemo.data.Note
import net.eggc.ryoikumemo.data.Task
import net.eggc.ryoikumemo.data.TaskRepository
import net.eggc.ryoikumemo.ui.WhileUiSubscribed
import net.eggc.ryoikumemo.ui.flatMapNote
import net.eggc.ryoikumemo.ui.launchCatching

data class TaskUiState(
    /** 読み込み中は null */
    val tasks: List<Task>? = null,
    val isProcessing: Boolean = false,
)

sealed interface TaskEvent {
    data object Added : TaskEvent
    data class Failed(val message: String) : TaskEvent
}

class TaskViewModel(
    private val taskRepository: TaskRepository,
    private val currentNote: StateFlow<Note?>,
) : ViewModel() {
    private val isProcessing = MutableStateFlow(false)

    val uiState: StateFlow<TaskUiState> = combine(
        currentNote.flatMapNote { taskRepository.getTasksFlow(it.ownerId, it.id) },
        isProcessing,
        ::TaskUiState,
    ).stateIn(viewModelScope, WhileUiSubscribed, TaskUiState())

    private val _events = Channel<TaskEvent>(Channel.BUFFERED)
    val events: Flow<TaskEvent> = _events.receiveAsFlow()

    fun add(name: String) = process("タスクの作成に失敗しました") { note ->
        taskRepository.createTask(note.ownerId, note.id, name)
        _events.send(TaskEvent.Added)
    }

    fun toggle(task: Task) = process("タスクの更新に失敗しました") { note ->
        taskRepository.updateTaskProgress(note.ownerId, note.id, task.id, !task.isCompleted)
    }

    fun delete(task: Task) = process("タスクの削除に失敗しました") { note ->
        taskRepository.deleteTask(note.ownerId, note.id, task.id)
    }

    private fun process(failureMessage: String, block: suspend (Note) -> Unit) {
        val note = currentNote.value ?: return
        if (isProcessing.value) return
        isProcessing.value = true
        launchCatching(onFailure = { _events.send(TaskEvent.Failed(failureMessage)) }) { block(note) }
            .invokeOnCompletion { isProcessing.value = false }
    }
}
