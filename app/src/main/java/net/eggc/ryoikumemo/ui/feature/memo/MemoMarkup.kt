package net.eggc.ryoikumemo.ui.feature.memo

sealed interface MemoLine {
    /** [index] は本文の何行目か。折りたたみの識別に使う */
    val index: Int

    data class Heading(override val index: Int, val level: Int, val text: String) : MemoLine
    data class Bullet(override val index: Int, val text: String) : MemoLine
    data class Text(override val index: Int, val text: String) : MemoLine
}

private val HEADING = Regex("""^(#{1,2})\s+(.*)$""")
private val BULLET = Regex("""^\s*[-・]\s*(.*)$""")

fun parseMemo(body: String): List<MemoLine> = body.lines().mapIndexed { index, line ->
    val heading = HEADING.find(line)
    val bullet = BULLET.find(line)
    when {
        heading != null -> MemoLine.Heading(index, heading.groupValues[1].length, heading.groupValues[2])
        bullet != null -> MemoLine.Bullet(index, bullet.groupValues[1])
        else -> MemoLine.Text(index, line)
    }
}

/** 畳んだ見出しの下を、同じか上の階層の見出しが現れるまで隠す */
fun visibleLines(lines: List<MemoLine>, collapsed: Set<Int>): List<MemoLine> {
    var hiddenLevel: Int? = null
    return lines.filter { line ->
        val level = hiddenLevel
        if (line is MemoLine.Heading && (level == null || line.level <= level)) {
            hiddenLevel = if (line.index in collapsed) line.level else null
            true
        } else {
            level == null
        }
    }
}
