package net.eggc.ryoikumemo.data

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import net.eggc.ryoikumemo.fake.FakeAppPreferences
import net.eggc.ryoikumemo.fake.FakeAuthRepository
import net.eggc.ryoikumemo.fake.FakeNoteRepository
import net.eggc.ryoikumemo.fake.note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NoteSessionTest {
    private val auth = FakeAuthRepository()
    private val preferences = FakeAppPreferences()

    private fun TestScope.observe(repository: FakeNoteRepository) =
        NoteSession(auth, repository, preferences).also { session ->
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { session.observe() }
        }

    @Test
    fun restoresLastSelectedNoteWithoutFetching() = runTest {
        preferences.lastSelectedNote.value = note("b")
        val repository = FakeNoteRepository(note("a"), note("b"))

        assertEquals("b", observe(repository).currentNote.value?.id)
        assertEquals(0, repository.fetchCount)
    }

    @Test
    fun createsNoteForNewUser() = runTest {
        val repository = FakeNoteRepository()

        assertEquals("ノート1", observe(repository).currentNote.value?.name)
        assertEquals(1, repository.server.value.size)
    }

    @Test
    fun doesNotCreateNoteWhenOnlyTheSubscriptionIsEmpty() = runTest {
        val repository = FakeNoteRepository(note("a")).apply { observed.value = emptyList() }

        assertEquals("a", observe(repository).currentNote.value?.id)
        assertEquals(listOf(note("a")), repository.server.value)
    }

    @Test
    fun keepsCurrentNoteWhenItDisappearsUntilAsked() = runTest {
        val repository = FakeNoteRepository(note("a"), note("b"))
        val session = observe(repository)

        repository.set(listOf(note("b")))
        assertEquals("a", session.currentNote.value?.id)

        session.ensureCurrentNoteAvailable()
        assertEquals("b", session.currentNote.value?.id)
    }

    @Test
    fun clearsNotesOnSignOut() = runTest {
        val session = observe(FakeNoteRepository(note("a")))

        auth.signOut()

        assertNull(session.currentNote.value)
        assertEquals(emptyList<Note>(), session.notes.value)
    }
}
