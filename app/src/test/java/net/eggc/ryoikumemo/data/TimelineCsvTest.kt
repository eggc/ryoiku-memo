package net.eggc.ryoikumemo.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class TimelineCsvTest {
    private val zone = ZoneId.of("Asia/Tokyo")

    private fun stamp(hour: Int, type: StampType, note: String, operatorName: String? = null) = StampItem(
        LocalDateTime.of(2026, 4, 1, hour, 5, 9).atZone(zone).toInstant().toEpochMilli(),
        type,
        note,
        operatorName,
    )

    @Test
    fun buildsRowForEachStamp() {
        val csv = buildTimelineCsv(
            listOf(stamp(8, StampType.MEAL, "パン", "テスト"), stamp(21, StampType.SLEEP, "")),
            zone,
        )

        assertEquals(
            "日時,種類,メモ,操作者\n2026-04-01 08:05:09,ごはん,パン,テスト\n2026-04-01 21:05:09,ねる,,\n",
            csv,
        )
    }

    @Test
    fun replacesLineBreaksAndCommasInNote() {
        val csv = buildTimelineCsv(listOf(stamp(8, StampType.MEMO, "1行目\n2行目,続き")), zone)

        assertEquals("2026-04-01 08:05:09,メモ,1行目 2行目 続き,", csv.lines()[1])
    }

    @Test
    fun readsExportedCsv() {
        val stamps = listOf(stamp(8, StampType.MEAL, "パン"), stamp(21, StampType.SLEEP, ""))

        assertEquals(stamps, parseTimelineCsv(buildTimelineCsv(stamps, zone).lines(), zone))
    }

    @Test
    fun skipsUnreadableLines() {
        val lines = listOf(
            "日時,種類,メモ,操作者",
            "2026/04/01 08:05,ごはん,日時の形式が違う,",
            "2026-04-01 08:05:09,不明な種類,,",
            "2026-04-01 08:05:09",
            "",
            "2026-04-01 08:05:09,ごはん",
        )

        assertEquals(listOf(stamp(8, StampType.MEAL, "")), parseTimelineCsv(lines, zone))
    }
}
