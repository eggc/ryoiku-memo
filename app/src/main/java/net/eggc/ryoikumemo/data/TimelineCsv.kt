package net.eggc.ryoikumemo.data

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

private const val HEADER = "日時,種類,メモ,操作者"
private val DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

fun buildTimelineCsv(stamps: List<StampItem>, zone: ZoneId = ZoneId.systemDefault()): String = buildString {
    append("$HEADER\n")
    stamps.forEach { stamp ->
        val dateTime = DATE_TIME_FORMAT.format(Instant.ofEpochMilli(stamp.timestamp).atZone(zone))
        val columns = listOf(dateTime, stamp.type.label, stamp.note, stamp.operatorName.orEmpty())
        append(columns.joinToString(",", postfix = "\n") { it.quoteCsvIfNeeded() })
    }
}

/** 1行目は見出しとして読み飛ばす。日時か種類を読み取れない行は除く */
fun parseTimelineCsv(csv: String, zone: ZoneId = ZoneId.systemDefault()): List<StampItem> =
    parseCsvRows(csv).drop(1).mapNotNull { columns ->
        val type = StampType.entries.find { it.label == columns.getOrNull(1) } ?: return@mapNotNull null
        val dateTime = try {
            LocalDateTime.parse(columns[0], DATE_TIME_FORMAT)
        } catch (_: DateTimeParseException) {
            return@mapNotNull null
        }
        StampItem(dateTime.atZone(zone).toInstant().toEpochMilli(), type, columns.getOrElse(2) { "" })
    }
