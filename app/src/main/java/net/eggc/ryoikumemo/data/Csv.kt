package net.eggc.ryoikumemo.data

fun String.quoteCsvIfNeeded(): String =
    if (any { it in ",\"\r\n" }) "\"${replace("\"", "\"\"")}\"" else this

fun parseCsvRows(csv: String): List<List<String>> {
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
        // Android の正規表現は照合のたびに全文を写すので、行ごとには使わない
        if (csv.getOrNull(position) == '\r') position++
        if (csv.getOrNull(position) == '\n') position++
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
