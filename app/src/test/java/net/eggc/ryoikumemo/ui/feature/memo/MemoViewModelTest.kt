package net.eggc.ryoikumemo.ui.feature.memo

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import net.eggc.ryoikumemo.MainDispatcherRule
import net.eggc.ryoikumemo.data.Memo
import net.eggc.ryoikumemo.fake.FakeMemoRepository
import net.eggc.ryoikumemo.fake.note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MemoViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val repository = FakeMemoRepository()

    private fun TestScope.createViewModel() =
        MemoViewModel(SavedStateHandle(), repository, MutableStateFlow(note("a"))).also {
            backgroundScope.launch(Dispatchers.Main) { it.uiState.collect {} }
        }

    @Test
    fun opensNewMemoAfterSaving() = runTest {
        val viewModel = createViewModel()

        viewModel.startAdding()
        assertTrue(viewModel.uiState.value.isEditing)
        viewModel.save("食べ物", "りんご")

        assertFalse(viewModel.uiState.value.isEditing)
        assertEquals("食べ物", viewModel.uiState.value.opened?.title)
    }

    @Test
    fun overwritesOpenedMemo() = runTest {
        val memo = Memo("1", "古い", "", 0L)
        repository.memos.value = listOf(memo)
        val viewModel = createViewModel()

        viewModel.open(memo)
        viewModel.startEditing()
        viewModel.save("新しい", "")

        assertEquals(listOf("新しい"), repository.memos.value.map { it.title })
    }

    @Test
    fun returnsToListAfterDeleting() = runTest {
        val memo = Memo("1", "メモ", "", 0L)
        repository.memos.value = listOf(memo)
        val viewModel = createViewModel()

        viewModel.open(memo)
        viewModel.delete(memo)

        assertNull(viewModel.uiState.value.opened)
        assertEquals(emptyList<Memo>(), viewModel.uiState.value.memos)
    }
}
