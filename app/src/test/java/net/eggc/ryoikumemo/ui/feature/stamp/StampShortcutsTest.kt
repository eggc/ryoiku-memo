package net.eggc.ryoikumemo.ui.feature.stamp

import net.eggc.ryoikumemo.data.StampItem
import net.eggc.ryoikumemo.data.StampType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class StampShortcutsTest {
    private val now = LocalDateTime.of(2023, 10, 21, 9, 0)

    private fun millis(day: Int, hour: Int, month: Int = 10): Long =
        LocalDateTime.of(2023, month, day, hour, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun item(day: Int, hour: Int, type: StampType, note: String, month: Int = 10) =
        StampItem(millis(day, hour, month), type, note)

    private fun build(vararg items: StampItem, hidden: Set<String> = emptySet()) =
        buildStampShortcuts(items.toList(), now, hidden, ZoneOffset.UTC)

    @Test
    fun lastWeek_movesSameWeekdayRecordsToTodayInTimeOrder() {
        val result = build(
            item(14, 15, StampType.OUTING, "park"),
            item(14, 10, StampType.OUTING, "shop"),
            item(14, 7, StampType.WAKE_UP, ""),
            item(15, 10, StampType.OUTING, "other day"),
        )

        assertEquals(
            listOf(
                StampShortcut(StampType.WAKE_UP, "", millis(21, 7)),
                StampShortcut(StampType.OUTING, "shop", millis(21, 10)),
                StampShortcut(StampType.OUTING, "park", millis(21, 15)),
            ),
            result.lastWeek,
        )
    }

    @Test
    fun excludesMemoAndHiddenTypes() {
        val result = build(
            item(14, 10, StampType.MEMO, "memo"),
            item(13, 10, StampType.MEMO, "memo"),
            item(14, 11, StampType.OUTING, "shop"),
            item(13, 11, StampType.OUTING, "shop"),
            hidden = setOf(StampType.OUTING.name),
        )

        assertEquals(StampShortcuts(), result)
    }

    @Test
    fun frequent_ordersRepeatedPairsByCountThenRecency() {
        val result = build(
            item(1, 10, StampType.OUTING, "park"),
            item(2, 10, StampType.OUTING, "park"),
            item(3, 10, StampType.OUTING, "shop"),
            item(4, 10, StampType.OUTING, "shop"),
            item(5, 10, StampType.OUTING, "shop"),
            item(6, 10, StampType.FUN, "pool"),
            item(7, 10, StampType.FUN, "pool"),
            item(8, 10, StampType.FUN, "once"),
            item(9, 10, StampType.POO, ""),
            item(10, 10, StampType.POO, ""),
        )

        assertEquals(listOf("shop", "pool", "park"), result.frequent.map { it.note })
    }

    private fun at(day: Int, hour: Int, minute: Int, note: String = "school") =
        StampItem(millis(day, hour) + minute * 60_000L, StampType.OUTING, note)

    @Test
    fun frequent_presetsUsualTime() {
        val result = build(at(16, 8, 20), at(17, 8, 30), at(18, 8, 35), at(19, 8, 40), at(20, 13, 0))

        val shortcut = result.frequent.single()
        assertEquals(millis(21, 8) + 35 * 60_000L, shortcut.timestamp)
        assertEquals(true, shortcut.hasPresetTime)
    }

    @Test
    fun frequent_usesNowWhenTimesVary() {
        val result = build(at(18, 8, 0), at(19, 12, 0), at(20, 17, 0))

        val shortcut = result.frequent.single()
        assertEquals(millis(21, 9), shortcut.timestamp)
        assertEquals(false, shortcut.hasPresetTime)
    }

    @Test
    fun frequent_findsUsualTimeAcrossMidnight() {
        val result = build(at(18, 23, 50), at(20, 0, 10))

        assertEquals(millis(21, 0), result.frequent.single().timestamp)
    }

    @Test
    fun frequent_ignoresOldAndFutureRecords() {
        val result = build(
            item(1, 10, StampType.OUTING, "old", month = 9),
            item(2, 10, StampType.OUTING, "old", month = 9),
            item(22, 10, StampType.OUTING, "future"),
            item(23, 10, StampType.OUTING, "future"),
        )

        assertEquals(emptyList<StampShortcut>(), result.frequent)
    }

    @Test
    fun avoidsTimestampOfExistingRecord() {
        val result = build(
            item(14, 7, StampType.WAKE_UP, ""),
            item(21, 7, StampType.WAKE_UP, ""),
        )

        assertEquals(millis(21, 7) + 1, result.lastWeek.single().timestamp)
    }
}
