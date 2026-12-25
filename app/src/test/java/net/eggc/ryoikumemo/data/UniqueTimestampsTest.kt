package net.eggc.ryoikumemo.data

import org.junit.Assert.assertEquals
import org.junit.Test

class UniqueTimestampsTest {
    private fun item(timestamp: Long, note: String) = StampItem(timestamp, StampType.MEMO, note)

    @Test
    fun shiftsDifferentRecordsAtTheSameTime() {
        val result = assignUniqueTimestamps(listOf(item(1000, "a"), item(1000, "b"), item(1001, "c")))

        assertEquals(listOf(item(1000, "a"), item(1001, "b"), item(1002, "c")), result)
    }

    @Test
    fun mergesIdenticalRecords() {
        val result = assignUniqueTimestamps(listOf(item(1000, "a"), item(1000, "b"), item(1000, "b")))

        assertEquals(listOf(item(1000, "a"), item(1001, "b")), result)
    }
}
