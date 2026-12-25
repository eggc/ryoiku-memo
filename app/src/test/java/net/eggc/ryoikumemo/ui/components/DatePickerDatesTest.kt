package net.eggc.ryoikumemo.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class DatePickerDatesTest {
    private val tokyo = ZoneId.of("Asia/Tokyo")

    private fun millis(text: String, zone: ZoneId = tokyo): Long =
        LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun earlyMorningKeepsTheSameDateThroughThePicker() {
        val timestamp = millis("2026-12-25T07:00:00")

        val pickerMillis = timestampToLocalDate(timestamp, tokyo).toDatePickerMillis()

        assertEquals(LocalDate.of(2026, 12, 25), datePickerMillisToLocalDate(pickerMillis))
    }

    @Test
    fun pickerMillisIsMidnightUtc() {
        assertEquals(
            millis("2026-12-25T00:00:00", ZoneId.of("UTC")),
            LocalDate.of(2026, 12, 25).toDatePickerMillis(),
        )
    }

    @Test
    fun replaceDateKeepsTimeOfDay() {
        val timestamp = millis("2026-12-25T07:30:15.123")

        val replaced = replaceDate(timestamp, LocalDate.of(2027, 1, 3), tokyo)

        assertEquals(millis("2027-01-03T07:30:15.123"), replaced)
    }
}
