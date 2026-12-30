package net.eggc.ryoikumemo.data

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

private const val HEADER = "日時,種類,メモ,操作者"
private val DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
private val LINE_BREAK = Regex("\r\n|\r|\n")

fun buildTimelineCsv(stamps: List<StampItem>, zone: ZoneId = ZoneId.systemDefault()): String = buildString {
    append("$HEADER\n")
    stamps.forEach { stamp ->
        val dateTime = DATE_TIME_FORMAT.format(Instant.ofEpochMilli(stamp.timestamp).atZone(zone))
        val columns = listOf(dateTime, stamp.type.label, stamp.note, stamp.operatorName.orEmpty())
        append(columns.joinToString(",", postfix = "\n") { it.quoteIfNeeded() })
    }
}

/** 1行目は見出しとして読み飛ばす。日時か種類を読み取れない行は除く */
fun parseTimelineCsv(csv: String, zone: ZoneId = ZoneId.systemDefault()): List<StampItem> =
    parseRows(csv).drop(1).mapNotNull { columns ->
        val type = StampType.entries.find { it.label == columns.getOrNull(1) } ?: return@mapNotNull null
        val dateTime = try {
            LocalDateTime.parse(columns[0], DATE_TIME_FORMAT)
        } catch (_: DateTimeParseException) {
            return@mapNotNull null
        }
        StampItem(dateTime.atZone(zone).toInstant().toEpochMilli(), type, columns.getOrElse(2) { "" })
    }

private fun String.quoteIfNeeded(): String =
    if (any { it in ",\"\r\n" }) "\"${replace("\"", "\"\"")}\"" else this

private fun parseRows(csv: String): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    var columns = mutableListOf<String>()
    var position = 0
    while (position < csv.length) {
        val quoted = readQuoted(csv, position)
        val end = quoted?.end ?: csv.indexOfAny(charArrayOf(',', '\r', '\n'), position).orEnd(csv)
        columns.add(quoted?.value ?: csv.substring(position, end))
        position = end
        if (csv.getOrNull(position) == ',') {
            position++
            if (position < csv.length) continue
            columns.add("")
        }
        rows.add(columns)
        columns = mutableListOf()
        position += LINE_BREAK.matchAt(csv, position)?.value?.length ?: 0
    }
    return rows
}

private fun Int.orEnd(text: String) = if (this < 0) text.length else this

private class Quoted(val value: String, val end: Int)

/**
 * [start] から始まる、引用符で囲まれた項目を読む。
 * 以前の形式では引用符をそのまま書き出していたので、正しく閉じていなければ囲みとみなさず null を返す。
 */
private fun readQuoted(csv: String, start: Int): Quoted? {
    if (csv[start] != '"') return null
    var position = start + 1
    while (true) {
        val quote = csv.indexOf('"', position)
        if (quote < 0) return null
        val next = csv.getOrNull(quote + 1)
        if (next == '"') {
            position = quote + 2
            continue
        }
        if (next != null && next !in ",\r\n") return null
        return Quoted(csv.substring(start + 1, quote).replace("\"\"", "\""), quote + 1)
    }
}
