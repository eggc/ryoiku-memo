package net.eggc.ryoikumemo.ui.feature.note

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import net.eggc.ryoikumemo.MainDispatcherRule
import net.eggc.ryoikumemo.data.NoteSession
import net.eggc.ryoikumemo.data.SharedNoteInfo
import net.eggc.ryoikumemo.fake.FakeAppPreferences
import net.eggc.ryoikumemo.fake.FakeAuthRepository
import net.eggc.ryoikumemo.fake.FakeNoteRepository
import net.eggc.ryoikumemo.fake.note
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NoteViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val auth = FakeAuthRepository()
    private val repository = FakeNoteRepository(note("a"), note("b"))
    private val session = NoteSession(auth, repository, FakeAppPreferences())

    private fun TestScope.createViewModel(): NoteViewModel {
        backgroundScope.launch(Dispatchers.Main) { session.observe() }
        return NoteViewModel(repository, session, auth).also {
            backgroundScope.launch(Dispatchers.Main) { it.uiState.collect {} }
        }
    }

    @Test
    fun selectsNote() = runTest {
        val viewModel = createViewModel()

        viewModel.select(note("b"))

        assertEquals(NoteEvent.Selected, viewModel.events.first())
        assertEquals("b", viewModel.uiState.value.currentNoteId)
    }

    @Test
    fun renamingFollowsOnlyTheCurrentNote() = runTest {
        val viewModel = createViewModel()

        viewModel.update(note("b", "別のノート"))
        assertEquals("a", session.currentNote.value?.id)

        viewModel.update(note("a", "新しい名前"))
        assertEquals("新しい名前", session.currentNote.value?.name)
    }

    @Test
    fun showsSubscribedNotesIncludingMissingOnes() = runTest {
        val info = SharedNoteInfo("n", "other", "相手のノート")
        repository.sharedNotes["found"] = info
        val viewModel = createViewModel()

        viewModel.subscribe("found")
        viewModel.subscribe("missing")

        assertEquals(
            listOf(SubscribedNote("found", info), SubscribedNote("missing", null)),
            viewModel.uiState.value.subscribedNotes,
        )
    }
}
