package net.eggc.ryoikumemo.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

private const val HEADER = "Date,Temperature_Celsius(℃),Relative_Humidity(%),DPT(℃),VPD(kPa),Abs Humidity(g/m³)"

class SwitchBotCsvTest {
    @Test
    fun groupsReadingsByDayOfNearestHour() {
        val csv = "\uFEFF$HEADER\r\n2023-06-21 15:52,27.6,50,16.2,1.85,13.30\r\n2023-06-21 17:29,27.5,49,15.8,1.87,12.96\r\n" +
            "2023-06-21 23:30,27.3,51,16.3,1.78,13.34\r\n"

        val expected = listOf(
            RoomClimateDay(LocalDate.of(2023, 6, 21), listOf(RoomReading(16, 27.6, 50.0), RoomReading(17, 27.5, 49.0))),
            RoomClimateDay(LocalDate.of(2023, 6, 22), listOf(RoomReading(0, 27.3, 51.0))),
        )
        assertEquals(expected, parseSwitchBotCsv(csv))
    }

    @Test
    fun keepsReadingNearestToHour() {
        val csv = "$HEADER\n2023-06-21 15:24,4,50,,,\n2023-06-21 15:09,3,50,,,\n2023-06-21 14:54,2,50,,,\n2023-06-21 14:39,1,50,,,"

        val expected = RoomClimateDay(LocalDate.of(2023, 6, 21), listOf(RoomReading(15, 2.0, 50.0)))
        assertEquals(listOf(expected), parseSwitchBotCsv(csv))
    }

    @Test
    fun skipsUnreadableRows() {
        val csv = "$HEADER\nbroken\n2023-06-21 15:52,,50,,,\n2023-06-21 17:00,27.5,49,,,\n"

        val expected = RoomClimateDay(LocalDate.of(2023, 6, 21), listOf(RoomReading(17, 27.5, 49.0)))
        assertEquals(listOf(expected), parseSwitchBotCsv(csv))
    }

    @Test
    fun rejectsOtherFormats() {
        assertNull(parseSwitchBotCsv(""))
        assertNull(parseSwitchBotCsv("日時,種類,メモ,操作者\n2023-06-21 15:52:00,メモ,a,"))
        assertNull(parseSwitchBotCsv(HEADER.replace("Celsius(℃)", "Fahrenheit(℉)") + "\n2023-06-21 15:52,81.7,50,,,"))
    }
}
