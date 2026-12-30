package net.eggc.ryoikumemo.ui.feature.stamp

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import net.eggc.ryoikumemo.MainDispatcherRule
import net.eggc.ryoikumemo.data.StampType
import net.eggc.ryoikumemo.fake.FakeAppPreferences
import net.eggc.ryoikumemo.fake.FakeTimelineRepository
import net.eggc.ryoikumemo.fake.note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class StampAddViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val preferences = FakeAppPreferences()

    private fun TestScope.createViewModel() =
        StampAddViewModel(FakeTimelineRepository(), preferences, MutableStateFlow(note("a"))).also {
            backgroundScope.launch(Dispatchers.Main) { it.uiState.collect {} }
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
