package net.eggc.ryoikumemo.ui.feature.task

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import net.eggc.ryoikumemo.MainDispatcherRule
import net.eggc.ryoikumemo.data.Note
import net.eggc.ryoikumemo.fake.FakeTaskRepository
import net.eggc.ryoikumemo.fake.note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TaskViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val repository = FakeTaskRepository()
    private val currentNote = MutableStateFlow<Note?>(note("a"))

    private fun TestScope.createViewModel() = TaskViewModel(repository, currentNote).also {
        backgroundScope.launch(Dispatchers.Main) { it.uiState.collect {} }
    }

    @Test
    fun addsAndCompletesTask() = runTest {
        val viewModel = createViewModel()

        viewModel.add("買い物")
        assertEquals(TaskEvent.Added, viewModel.events.first())
        viewModel.toggle(viewModel.uiState.value.tasks!!.single())

        assertTrue(viewModel.uiState.value.tasks!!.single().isCompleted)
        assertFalse(viewModel.uiState.value.isProcessing)
    }

    @Test
    fun reportsFailureAndAcceptsNextOperation() = runTest {
        repository.isFailing = true
        val viewModel = createViewModel()

        viewModel.add("買い物")

        assertEquals(TaskEvent.Failed("タスクの作成に失敗しました"), viewModel.events.first())
        assertFalse(viewModel.uiState.value.isProcessing)
    }

    @Test
    fun followsCurrentNote() = runTest {
        repository.createTask("me", "b", "b のタスク")
        val viewModel = createViewModel()
        assertEquals(emptyList<String>(), viewModel.uiState.value.tasks?.map { it.name })

        currentNote.value = note("b")

        assertEquals(listOf("b のタスク"), viewModel.uiState.value.tasks?.map { it.name })
    }
}
