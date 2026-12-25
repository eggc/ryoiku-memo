package net.eggc.ryoikumemo.ui.feature.graph

import net.eggc.ryoikumemo.data.StampItem
import net.eggc.ryoikumemo.data.StampType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class SleepIntervalsTest {

    private fun stamp(type: StampType, day: Int, hour: Int, month: Int = 4) = StampItem(
        LocalDateTime.of(2026, month, day, hour, 0).toInstant(ZoneOffset.UTC).toEpochMilli(),
        type,
        "",
    )

    @Test
    fun splitsSleepByDay() {
        val intervals = buildSleepIntervals(
            listOf(
                stamp(StampType.SLEEP, 1, 21),
                stamp(StampType.WAKE_UP, 2, 6),
                stamp(StampType.SLEEP, 2, 13),
                stamp(StampType.WAKE_UP, 2, 14),
                stamp(StampType.FUN, 2, 15),
                stamp(StampType.SLEEP, 1, 21, month = 3),
            ),
            LocalDate.of(2026, 4, 1),
            ZoneOffset.UTC,
        )

        assertEquals(
            mapOf(1 to listOf(1260f to 1439f), 2 to listOf(0f to 360f, 780f to 840f)),
            intervals,
        )
    }
}
