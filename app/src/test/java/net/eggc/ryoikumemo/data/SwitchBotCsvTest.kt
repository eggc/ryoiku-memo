package net.eggc.ryoikumemo.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

private const val HEADER = "Date,Temperature_Celsius(℃),Relative_Humidity(%),DPT(℃),VPD(kPa),Abs Humidity(g/m³)"

class SwitchBotCsvTest {
    @Test
    fun groupsReadingsByDay() {
        val csv = "\uFEFF$HEADER\r\n2023-06-21 15:52,27.6,50,16.2,1.85,13.30\r\n2023-06-21 16:52,27.5,49,15.8,1.87,12.96\r\n" +
            "2023-06-22 00:52,27.3,51,16.3,1.78,13.34\r\n"

        val expected = listOf(
            RoomClimateDay(
                LocalDate.of(2023, 6, 21),
                listOf(
                    RoomReading(LocalTime.of(15, 52), 27.6, 50.0, 16.2, 1.85, 13.30),
                    RoomReading(LocalTime.of(16, 52), 27.5, 49.0, 15.8, 1.87, 12.96),
                ),
            ),
            RoomClimateDay(
                LocalDate.of(2023, 6, 22),
                listOf(RoomReading(LocalTime.of(0, 52), 27.3, 51.0, 16.3, 1.78, 13.34)),
            ),
        )
        assertEquals(expected, parseSwitchBotCsv(csv))
    }

    @Test
    fun keepsFirstReadingOfEachHour() {
        val csv = "$HEADER\n2023-06-21 15:54,3,50,,,\n2023-06-21 15:24,1,50,,,\n2023-06-21 16:09,4,50,,,\n2023-06-22 15:39,5,50,,,"

        val times = parseSwitchBotCsv(csv)?.map { day -> day.readings.map { it.time } }

        assertEquals(listOf(listOf(LocalTime.of(15, 24), LocalTime.of(16, 9)), listOf(LocalTime.of(15, 39))), times)
    }

    @Test
    fun skipsUnreadableRows() {
        val csv = "$HEADER\nbroken\n2023-06-21 15:52,,50,,,\n2023-06-21 16:52,27.5,49,,,\n"

        val expected = RoomClimateDay(LocalDate.of(2023, 6, 21), listOf(RoomReading(LocalTime.of(16, 52), 27.5, 49.0)))
        assertEquals(listOf(expected), parseSwitchBotCsv(csv))
    }

    @Test
    fun rejectsOtherFormats() {
        assertNull(parseSwitchBotCsv(""))
        assertNull(parseSwitchBotCsv("日時,種類,メモ,操作者\n2023-06-21 15:52:00,メモ,a,"))
        assertNull(parseSwitchBotCsv(HEADER.replace("Celsius(℃)", "Fahrenheit(℉)") + "\n2023-06-21 15:52,81.7,50,,,"))
    }
}
