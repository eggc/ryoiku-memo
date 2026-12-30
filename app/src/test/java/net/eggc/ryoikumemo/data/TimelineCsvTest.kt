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
    fun quotesOnlyWhenNeeded() {
        val csv = buildTimelineCsv(listOf(stamp(8, StampType.MEMO, "1行目\n2行目,\"続き\"")), zone)

        assertEquals("日時,種類,メモ,操作者\n2026-04-01 08:05:09,メモ,\"1行目\n2行目,\"\"続き\"\"\",\n", csv)
    }

    @Test
    fun restoresExportedStamps() {
        val notes = listOf("パン", "", "1行目\n2行目", "a,b", "\"引用\"", "\"", "\r\n", ",", "最後\n")
        val stamps = notes.mapIndexed { hour, note -> stamp(hour, StampType.MEMO, note) }

        assertEquals(stamps, parseTimelineCsv(buildTimelineCsv(stamps, zone), zone))
    }

    @Test
    fun operatorNameDoesNotBreakRows() {
        val stamps = listOf(stamp(8, StampType.MEAL, "パン", "テスト,\n太郎"), stamp(9, StampType.MEMO, "次"))

        assertEquals(listOf("パン", "次"), parseTimelineCsv(buildTimelineCsv(stamps, zone), zone).map { it.note })
    }

    @Test
    fun readsQuotesOfOldFormatAsText() {
        val csv = """
            日時,種類,メモ,操作者
            2026-04-01 08:05:09,メモ,"いただきます" と言えた,
            2026-04-01 09:05:09,メモ,"閉じ忘れ,
            2026-04-01 10:05:09,メモ,次の行,
        """.trimIndent()

        assertEquals(
            listOf("\"いただきます\" と言えた", "\"閉じ忘れ", "次の行"),
            parseTimelineCsv(csv, zone).map { it.note },
        )
    }

    @Test
    fun readsWindowsLineBreaks() {
        val csv = "日時,種類,メモ,操作者\r\n2026-04-01 08:05:09,ごはん,パン,\r\n2026-04-01 21:05:09,ねる,,\r\n"

        assertEquals(
            listOf(stamp(8, StampType.MEAL, "パン"), stamp(21, StampType.SLEEP, "")),
            parseTimelineCsv(csv, zone),
        )
    }

    @Test
    fun skipsUnreadableLines() {
        val csv = """
            日時,種類,メモ,操作者
            2026/04/01 08:05,ごはん,日時の形式が違う,
            2026-04-01 08:05:09,不明な種類,,
            2026-04-01 08:05:09

            2026-04-01 08:05:09,ごはん
        """.trimIndent()

        assertEquals(listOf(stamp(8, StampType.MEAL, "")), parseTimelineCsv(csv, zone))
    }
}
