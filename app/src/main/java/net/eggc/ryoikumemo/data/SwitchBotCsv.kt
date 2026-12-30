package net.eggc.ryoikumemo.data

import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

private val DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm[:ss]")

/**
 * SwitchBot の温湿度計が書き出した CSV を日ごとに分ける。形式が違えば null を返し、読み取れない行は除く。
 * グラフには1時間ごとで足りるので、計測を最も近い正時の値とみなし、重なれば正時に近いほうを残す。
 */
fun parseSwitchBotCsv(csv: String): List<RoomClimateDay>? {
    val rows = parseCsvRows(csv.removePrefix("\uFEFF"))
    val header = rows.firstOrNull() ?: return null
    fun column(name: String) = header.indexOfFirst { it.trim().startsWith(name) }

    val date = column("Date")
    // 華氏の列を摂氏として保存しないように、単位まで確かめる
    val temperature = column("Temperature_Celsius")
    val humidity = column("Relative_Humidity")
    if (date < 0 || temperature < 0 || humidity < 0) return null

    return rows.drop(1)
        .mapNotNull { row ->
            fun number(index: Int) = row.getOrNull(index)?.trim()?.toDoubleOrNull()?.takeIf { it.isFinite() }
            Measurement(
                time = row.getOrNull(date)?.let(::parseDateTime) ?: return@mapNotNull null,
                temperature = number(temperature) ?: return@mapNotNull null,
                humidity = number(humidity) ?: return@mapNotNull null,
            )
        }
        .groupBy { it.nearestHour }
        .toSortedMap()
        .map { (hour, measurements) ->
            val nearest = measurements.minBy { Duration.between(hour, it.time).abs() }
            hour.toLocalDate() to RoomReading(hour.hour, nearest.temperature, nearest.humidity)
        }
        .groupBy({ it.first }, { it.second })
        .map { (day, readings) -> RoomClimateDay(day, readings) }
}

private class Measurement(val time: LocalDateTime, val temperature: Double, val humidity: Double) {
    val nearestHour: LocalDateTime = time.plusMinutes(30).truncatedTo(ChronoUnit.HOURS)
}

private fun parseDateTime(text: String): LocalDateTime? = try {
    LocalDateTime.parse(text.trim(), DATE_TIME_FORMAT)
} catch (_: DateTimeParseException) {
    null
}
