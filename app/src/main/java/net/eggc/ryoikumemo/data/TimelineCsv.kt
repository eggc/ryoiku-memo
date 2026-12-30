package net.eggc.ryoikumemo.data

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

private const val HEADER = "日時,種類,メモ,操作者"
private val DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

/** 列がずれないように、メモの改行とカンマは空白に置き換える */
fun buildTimelineCsv(stamps: List<StampItem>, zone: ZoneId = ZoneId.systemDefault()): String = buildString {
    append("$HEADER\n")
    stamps.forEach { stamp ->
        val dateTime = DATE_TIME_FORMAT.format(Instant.ofEpochMilli(stamp.timestamp).atZone(zone))
        val note = stamp.note.replace("\n", " ").replace(",", " ")
        append("$dateTime,${stamp.type.label},$note,${stamp.operatorName.orEmpty()}\n")
    }
}

/** [lines] の1行目は見出しとして読み飛ばす。日時か種類を読み取れない行は除く */
fun parseTimelineCsv(lines: List<String>, zone: ZoneId = ZoneId.systemDefault()): List<StampItem> =
    lines.drop(1).mapNotNull { line ->
        val columns = line.split(",", limit = 4)
        val type = StampType.entries.find { it.label == columns.getOrNull(1) } ?: return@mapNotNull null
        val dateTime = try {
            LocalDateTime.parse(columns[0], DATE_TIME_FORMAT)
        } catch (_: DateTimeParseException) {
            return@mapNotNull null
        }
        StampItem(dateTime.atZone(zone).toInstant().toEpochMilli(), type, columns.getOrElse(2) { "" })
    }
