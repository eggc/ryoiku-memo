package net.eggc.ryoikumemo.ui

import net.eggc.ryoikumemo.data.Note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoteSelectionTest {
    private val own = Note(id = "own", name = "自分のノート", ownerId = "me")
    private val shared = Note(id = "shared", name = "相手のノート", sharedId = "share-id", ownerId = "other")

    @Test
    fun returnsNullWhenNothingWasSelected() {
        assertNull(findSelectableNote(null, listOf(own), emptyList()))
    }

    @Test
    fun returnsLatestContentOfOwnNote() {
        val renamed = own.copy(name = "新しい名前")

        assertEquals(renamed, findSelectableNote(own, listOf(renamed), emptyList()))
    }

    @Test
    fun keepsOwnNoteThatIsShared() {
        val ownShared = own.copy(sharedId = "my-share-id")

        assertEquals(ownShared, findSelectableNote(ownShared, listOf(ownShared), emptyList()))
    }

    @Test
    fun keepsSubscribedNote() {
        assertEquals(shared, findSelectableNote(shared, listOf(own), listOf("share-id")))
    }

    @Test
    fun returnsNullWhenNoteIsNoLongerAvailable() {
        assertNull(findSelectableNote(own, emptyList(), emptyList()))
        assertNull(findSelectableNote(shared, listOf(own), emptyList()))
    }
}
