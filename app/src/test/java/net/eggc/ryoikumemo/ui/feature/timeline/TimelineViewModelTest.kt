package net.eggc.ryoikumemo.ui.feature.timeline

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import net.eggc.ryoikumemo.MainDispatcherRule
import net.eggc.ryoikumemo.data.StampItem
import net.eggc.ryoikumemo.data.StampType
import net.eggc.ryoikumemo.data.TimelineItem
import net.eggc.ryoikumemo.fake.FakeAppPreferences
import net.eggc.ryoikumemo.fake.FakeTimelineRepository
import net.eggc.ryoikumemo.fake.note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class TimelineViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val stamp = StampItem(1L, StampType.MEMO, "記録")
    private val repository = FakeTimelineRepository().apply { stamps.value = mapOf("a" to listOf(stamp)) }
    private val preferences = FakeAppPreferences()
    private val viewModel by lazy { TimelineViewModel(repository, preferences, MutableStateFlow(note("a"))) }

    @Test
    fun excludesHiddenTypesFromFilter() = runTest {
        preferences.hiddenStampTypes.value = setOf(StampType.POO.name)

        assertFalse(StampType.POO in viewModel.uiState.first { it.filterTypes.isNotEmpty() }.filterTypes)
    }

    @Test
    fun deletesItem() = runTest {
        viewModel.delete(stamp)

        assertEquals("削除しました", viewModel.messages.first())
        assertEquals(emptyList<TimelineItem>(), viewModel.monthItems(LocalDate.now()).filterNotNull().first())
    }

    @Test
    fun reportsFailureOfDeletion() = runTest {
        repository.isFailing = true

        viewModel.delete(stamp)

        assertEquals("データの削除に失敗しました", viewModel.messages.first())
    }
}
