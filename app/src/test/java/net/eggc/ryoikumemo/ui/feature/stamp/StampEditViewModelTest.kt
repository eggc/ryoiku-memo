package net.eggc.ryoikumemo.ui.feature.stamp

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import net.eggc.ryoikumemo.MainDispatcherRule
import net.eggc.ryoikumemo.data.Note
import net.eggc.ryoikumemo.data.StampItem
import net.eggc.ryoikumemo.data.StampType
import net.eggc.ryoikumemo.fake.FakeTimelineRepository
import net.eggc.ryoikumemo.fake.note
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class StampEditViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val stamp = StampItem(1L, StampType.FUN, "公園")
    private val repository = FakeTimelineRepository().apply { stamps.value = mapOf("a" to listOf(stamp)) }
    private val currentNote = MutableStateFlow<Note?>(note("a"))

    private fun createViewModel(target: StampEditTarget) = StampEditViewModel(target, repository, currentNote)

    @Test
    fun editReplacesRecord() = runTest {
        val viewModel = createViewModel(StampEditTarget.Edit(1L))

        viewModel.save(2L, "動物園")

        assertEquals(StampEditEvent.Saved("保存しました"), viewModel.events.first())
        assertEquals(listOf(StampItem(2L, StampType.FUN, "動物園")), repository.stamps.value["a"])
    }

    @Test
    fun copyKeepsOriginal() = runTest {
        createViewModel(StampEditTarget.Copy(1L)).save(2L, "公園")

        assertEquals(listOf(stamp, stamp.copy(timestamp = 2L)), repository.stamps.value["a"])
    }

    @Test
    fun savesToTheNoteOpenedAtFirst() = runTest {
        val viewModel = createViewModel(StampEditTarget.Add(StampType.MEMO, "", 5L))

        currentNote.value = note("b")
        viewModel.save(5L, "メモ")

        assertEquals(setOf("a"), repository.stamps.value.keys)
    }

    @Test
    fun canRetryAfterFailure() = runTest {
        val viewModel = createViewModel(StampEditTarget.Edit(1L))

        repository.isFailing = true
        viewModel.save(1L, "動物園")
        assertEquals(StampEditEvent.Failed("保存に失敗しました"), viewModel.events.first())

        repository.isFailing = false
        viewModel.save(1L, "動物園")
        assertEquals("動物園", repository.stamps.value["a"]?.single()?.note)
    }

    @Test
    fun reportsMissingRecord() = runTest {
        assertEquals(StampEditEvent.NotFound, createViewModel(StampEditTarget.Edit(99L)).events.first())
    }
}
