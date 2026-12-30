package net.eggc.ryoikumemo.ui.feature.stamp

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import net.eggc.ryoikumemo.MainDispatcherRule
import net.eggc.ryoikumemo.data.StampItem
import net.eggc.ryoikumemo.data.StampType
import net.eggc.ryoikumemo.fake.FakeAppPreferences
import net.eggc.ryoikumemo.fake.FakeTimelineRepository
import net.eggc.ryoikumemo.fake.note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class StampAddViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val preferences = FakeAppPreferences()
    private val repository = FakeTimelineRepository()

    private fun TestScope.createViewModel() =
        StampAddViewModel(repository, preferences, MutableStateFlow(note("a"))).also {
            backgroundScope.launch(Dispatchers.Main) { it.uiState.collect {} }
        }

    @Test
    fun suggestsRecordsOfSameDayLastWeek() = runTest {
        val lastWeek = LocalDate.now().minusWeeks(1).atTime(18, 0)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        repository.stamps.value = mapOf("a" to listOf(StampItem(lastWeek, StampType.BATH, "")))

        val shortcuts = createViewModel().uiState.value.shortcuts

        assertEquals(listOf(StampType.BATH), shortcuts.lastWeek.map { it.type })
    }

    @Test
    fun savesCustomizationOnlyWhenFinished() = runTest {
        val viewModel = createViewModel()

        viewModel.startCustomizing()
        viewModel.setTypeVisible(StampType.POO, false)
        viewModel.setHiddenSections(setOf(ShortcutSection.FREQUENT.name))
        assertEquals(setOf("POO"), viewModel.uiState.value.visibility?.hiddenTypes)
        assertEquals(emptySet<String>(), preferences.hiddenStampTypes.value)

        viewModel.finishCustomizing()
        assertEquals(setOf("POO"), preferences.hiddenStampTypes.value)
        assertEquals(setOf("FREQUENT"), preferences.hiddenShortcutSections.value)
        assertFalse(viewModel.uiState.value.isCustomizing)
    }
}
