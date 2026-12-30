package net.eggc.ryoikumemo.ui.feature.review

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import net.eggc.ryoikumemo.MainDispatcherRule
import net.eggc.ryoikumemo.data.RoomClimateDay
import net.eggc.ryoikumemo.data.StampType
import net.eggc.ryoikumemo.fake.FakeAppPreferences
import net.eggc.ryoikumemo.fake.FakeRoomClimateRepository
import net.eggc.ryoikumemo.fake.FakeTimelineRepository
import net.eggc.ryoikumemo.fake.note
import net.eggc.ryoikumemo.ui.feature.graph.RoomMetric
import net.eggc.ryoikumemo.ui.feature.graph.SLEEP_TYPES
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.io.IOException
import java.time.LocalDate

class ReviewViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val preferences = FakeAppPreferences()
    private val roomClimate = FakeRoomClimateRepository()

    private fun createViewModel(createPdf: () -> File = { File("graph.pdf") }) =
        ReviewViewModel(FakeTimelineRepository(), roomClimate, preferences, MutableStateFlow(note("a"))) { _, _, _ ->
            createPdf()
        }

    private suspend fun ReviewViewModel.loadedState() = uiState.first { it.filterTypes.isNotEmpty() }

    @Test
    fun selectsAllTypesUntilChosen() = runTest {
        assertEquals(StampType.entries.toSet() - SLEEP_TYPES, createViewModel().loadedState().selectedTypes)
    }

    @Test
    fun keepsEmptySelection() = runTest {
        val viewModel = createViewModel()

        viewModel.selectTypes(emptySet())

        assertEquals(emptySet<StampType>(), viewModel.loadedState().selectedTypes)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun subscribesRoomClimateOnlyWhileShown() = runTest {
        roomClimate.days.value = listOf(RoomClimateDay(LocalDate.of(2023, 6, 21), emptyList()))
        val viewModel = createViewModel()
        val received = mutableListOf<List<RoomClimateDay>?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.monthRoomClimate(LocalDate.of(2023, 6, 1)).collect { received.add(it) }
        }
        assertEquals(0, roomClimate.subscriptionCount)

        viewModel.selectRoomMetric(RoomMetric.TEMPERATURE)
        assertEquals(roomClimate.days.value, received.last())

        viewModel.selectRoomMetric(RoomMetric.HUMIDITY)
        assertEquals(RoomMetric.HUMIDITY, viewModel.loadedState().roomMetric)
        assertEquals(1, roomClimate.subscriptionCount)

        viewModel.selectRoomMetric(null)
        assertEquals(null, received.last())
    }

    @Test
    fun reportsResultOfPdf() = runTest {
        val succeeding = createViewModel()
        succeeding.sharePdf(LocalDate.now(), emptySet())
        assertEquals(ReviewEvent.PdfCreated(File("graph.pdf")), succeeding.events.first())

        val failing = createViewModel { throw IOException("failed") }
        failing.sharePdf(LocalDate.now(), emptySet())
        assertEquals(ReviewEvent.PdfFailed, failing.events.first())
    }
}
