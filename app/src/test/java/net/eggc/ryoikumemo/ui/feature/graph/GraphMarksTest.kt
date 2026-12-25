package net.eggc.ryoikumemo.ui.feature.graph

import net.eggc.ryoikumemo.data.StampItem
import net.eggc.ryoikumemo.data.StampType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class GraphMarksTest {
    private val month = LocalDate.of(2023, 10, 1)

    private fun item(month: Int, day: Int, hour: Int, type: StampType) = StampItem(
        LocalDateTime.of(2023, month, day, hour, 30).toInstant(ZoneOffset.UTC).toEpochMilli(),
        type,
        "",
    )

    @Test
    fun groupsSelectedTypesByDayInTimeOrder() {
        val items = listOf(
            item(10, 2, 15, StampType.FUN),
            item(10, 2, 8, StampType.OUTING),
            item(10, 3, 9, StampType.FUN),
            item(10, 3, 10, StampType.POO),
            item(11, 2, 9, StampType.FUN),
        )

        val marks = buildGraphMarks(items, month, setOf(StampType.FUN, StampType.OUTING), ZoneOffset.UTC)

        assertEquals(
            mapOf(
                2 to listOf(GraphMark(StampType.OUTING, 8 * 60 + 30), GraphMark(StampType.FUN, 15 * 60 + 30)),
                3 to listOf(GraphMark(StampType.FUN, 9 * 60 + 30)),
            ),
            marks,
        )
    }

    @Test
    fun spreadPositions_separatesCloseMarks() {
        assertEquals(listOf(0f, 10f, 20f, 50f), spreadPositions(listOf(0f, 1f, 2f, 50f), 10f, 100f))
    }

    @Test
    fun spreadPositions_keepsMarksWithinMax() {
        assertEquals(listOf(80f, 90f, 100f), spreadPositions(listOf(98f, 99f, 100f), 10f, 100f))
    }

    @Test
    fun excludesSleepTypes() {
        val items = listOf(item(10, 2, 21, StampType.SLEEP), item(10, 3, 7, StampType.WAKE_UP))

        assertEquals(emptyMap<Int, List<GraphMark>>(), buildGraphMarks(items, month, SLEEP_TYPES, ZoneOffset.UTC))
    }
}
