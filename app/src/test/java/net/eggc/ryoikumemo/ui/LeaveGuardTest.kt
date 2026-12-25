package net.eggc.ryoikumemo.ui

import net.eggc.ryoikumemo.data.StampItem
import net.eggc.ryoikumemo.data.StampType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LeaveGuardTest {
    private val guard = LeaveGuard()
    private var left = 0

    @Test
    fun leavesImmediatelyWithoutChanges() {
        guard.request { left += 1 }

        assertEquals(1, left)
        assertFalse(guard.isConfirming.value)
    }

    @Test
    fun holdsLeavingUntilDiscarded() {
        guard.hasUnsavedChanges = true

        guard.request { left += 1 }

        assertEquals(0, left)
        assertTrue(guard.isConfirming.value)

        guard.discard()

        assertEquals(1, left)
        assertFalse(guard.isConfirming.value)
        assertFalse(guard.hasUnsavedChanges)
    }

    @Test
    fun keepEditingCancelsLeaving() {
        guard.hasUnsavedChanges = true
        guard.request { left += 1 }

        guard.keepEditing()

        assertEquals(0, left)
        assertFalse(guard.isConfirming.value)
        assertTrue(guard.hasUnsavedChanges)
    }

    @Test
    fun detectsChangesOfNoteAndTime() {
        val original = StampItem(1000L, StampType.MEMO, "memo")

        assertFalse(hasStampChanges(original, 1000L, "memo"))
        assertTrue(hasStampChanges(original, 1000L, "memo!"))
        assertTrue(hasStampChanges(original, 2000L, "memo"))
    }
}
