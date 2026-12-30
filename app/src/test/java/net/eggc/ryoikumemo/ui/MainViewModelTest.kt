package net.eggc.ryoikumemo.ui

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import net.eggc.ryoikumemo.MainDispatcherRule
import net.eggc.ryoikumemo.data.NoteSession
import net.eggc.ryoikumemo.fake.FakeAppPreferences
import net.eggc.ryoikumemo.fake.FakeAuthRepository
import net.eggc.ryoikumemo.fake.FakeNoteRepository
import net.eggc.ryoikumemo.fake.note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MainViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private fun createViewModel(): MainViewModel {
        val auth = FakeAuthRepository()
        return MainViewModel(auth, NoteSession(auth, FakeNoteRepository(note("a")), FakeAppPreferences()))
    }

    @Test
    fun navigatesImmediatelyWithoutChanges() = runTest {
        val viewModel = createViewModel()

        viewModel.navigateTo("tools")

        assertEquals(NavigationCommand.To("tools", discardsCurrent = false), viewModel.navigation.first())
    }

    @Test
    fun leavesScreenBehindWhenChangesAreDiscarded() = runTest {
        val viewModel = createViewModel()
        viewModel.setUnsavedChanges(true)

        viewModel.navigateTo("note")
        assertTrue(viewModel.isConfirmingDiscard.value)
        viewModel.discardChanges()

        assertFalse(viewModel.isConfirmingDiscard.value)
        assertEquals(NavigationCommand.To("note", discardsCurrent = true), viewModel.navigation.first())
    }
}
