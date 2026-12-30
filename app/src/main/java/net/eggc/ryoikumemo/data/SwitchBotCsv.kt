package net.eggc.ryoikumemo.data

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

private val DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm[:ss]")

/**
 * SwitchBot の温湿度計が書き出した CSV を日ごとに分ける。形式が違えば null を返し、読み取れない行は除く。
 * グラフには1時間ごとで足りるので、1時間に複数の計測があれば最初の1件だけを残す。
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
    val dewPoint = column("DPT")
    val vaporPressureDeficit = column("VPD")
    val absoluteHumidity = column("Abs Humidity")

    return rows.drop(1)
        .mapNotNull { row ->
            fun number(index: Int) = row.getOrNull(index)?.trim()?.toDoubleOrNull()?.takeIf { it.isFinite() }
            val dateTime = row.getOrNull(date)?.let(::parseDateTime) ?: return@mapNotNull null
            dateTime.toLocalDate() to RoomReading(
                time = dateTime.toLocalTime().withSecond(0),
                temperature = number(temperature) ?: return@mapNotNull null,
                humidity = number(humidity) ?: return@mapNotNull null,
                dewPoint = number(dewPoint),
                vaporPressureDeficit = number(vaporPressureDeficit),
                absoluteHumidity = number(absoluteHumidity),
            )
        }
        .groupBy({ it.first }, { it.second })
        .map { (day, readings) -> RoomClimateDay(day, readings.sortedBy { it.time }.distinctBy { it.time.hour }) }
}

private fun parseDateTime(text: String): LocalDateTime? = try {
    LocalDateTime.parse(text.trim(), DATE_TIME_FORMAT)
} catch (_: DateTimeParseException) {
    null
}
