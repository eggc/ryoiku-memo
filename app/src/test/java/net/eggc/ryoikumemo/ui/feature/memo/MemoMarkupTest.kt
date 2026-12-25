package net.eggc.ryoikumemo.ui.feature.memo

import org.junit.Assert.assertEquals
import org.junit.Test

class MemoMarkupTest {

    @Test
    fun parsesHeadingsBulletsAndText() {
        val lines = parseMemo("# A\n## B\n- c\n・d\n#e\n")

        assertEquals(
            listOf(
                MemoLine.Heading(0, 1, "A"),
                MemoLine.Heading(1, 2, "B"),
                MemoLine.Bullet(2, "c"),
                MemoLine.Bullet(3, "d"),
                MemoLine.Text(4, "#e"),
                MemoLine.Text(5, ""),
            ),
            lines,
        )
    }

    @Test
    fun collapsedHeadingHidesUntilSameOrHigherLevel() {
        val lines = parseMemo("# A\na\n## B\nb\n## C\nc\n# D\nd")
        fun visible(vararg collapsed: Int) = visibleLines(lines, collapsed.toSet()).map { it.index }

        assertEquals(listOf(0, 6, 7), visible(0))
        assertEquals(listOf(0, 1, 2, 4, 5, 6, 7), visible(2))
        assertEquals(listOf(0, 6, 7), visible(0, 2))
    }
}
