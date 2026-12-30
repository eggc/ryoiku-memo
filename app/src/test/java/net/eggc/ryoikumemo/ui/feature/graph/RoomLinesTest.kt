package net.eggc.ryoikumemo.ui.feature.graph

import net.eggc.ryoikumemo.data.RoomClimateDay
import net.eggc.ryoikumemo.data.RoomReading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class RoomLinesTest {
    private val month = LocalDate.of(2023, 6, 1)

    private fun reading(hour: Int, temperature: Double, humidity: Double = 50.0) =
        RoomReading(hour, temperature, humidity)

    @Test
    fun usesSameRangeForAllDaysOfMonth() {
        val days = listOf(
            RoomClimateDay(LocalDate.of(2023, 6, 1), listOf(reading(1, 20.0), reading(2, 25.0))),
            RoomClimateDay(LocalDate.of(2023, 6, 2), listOf(reading(0, 29.5))),
            RoomClimateDay(LocalDate.of(2023, 7, 1), listOf(reading(0, 99.0))),
        )

        val expected = RoomLines(
            min = 20,
            max = 30,
            segments = mapOf(
                1 to listOf(listOf(RoomPoint(1, 0f), RoomPoint(2, 0.5f))),
                2 to listOf(listOf(RoomPoint(0, 0.95f))),
            ),
        )
        assertEquals(expected, buildRoomLines(days, month, RoomMetric.TEMPERATURE))
    }

    @Test
    fun splitsLineWhereReadingsAreMissing() {
        val day = RoomClimateDay(month, listOf(reading(9, 20.0), reading(1, 20.0), reading(3, 20.0)))

        val segments = buildRoomLines(listOf(day), month, RoomMetric.HUMIDITY)?.segments?.get(1)

        assertEquals(listOf(listOf(1, 3), listOf(9)), segments?.map { line -> line.map { it.hour } })
    }

    @Test
    fun returnsNullWithoutReadings() {
        assertNull(buildRoomLines(listOf(RoomClimateDay(month, emptyList())), month, RoomMetric.TEMPERATURE))
    }
}
