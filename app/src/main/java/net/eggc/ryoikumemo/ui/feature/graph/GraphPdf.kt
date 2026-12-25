package net.eggc.ryoikumemo.ui.feature.graph

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.pdf.PdfDocument
import net.eggc.ryoikumemo.data.StampType
import net.eggc.ryoikumemo.data.TimelineItem
import java.io.File
import java.time.LocalDate

// 寸法の単位はポイント。A4 を横長に使う
private const val PAGE_WIDTH = 842
private const val PAGE_HEIGHT = 595
private const val MARGIN = 28f
private const val GRID_LEFT = 70f
private const val GRID_TOP = 58f
/** 30分と1日を同じ長さにして、方眼にする */
private const val DAY_HEIGHT = 15f
private const val HOUR_WIDTH = DAY_HEIGHT * 2
private const val MARK_RADIUS = 6.5f

/** 白黒で印刷しても見分けられるように、種類を1文字で表す。服薬は図形で描く */
private val StampType.symbol: String
    get() = when (this) {
        StampType.SLEEP, StampType.WAKE_UP -> ""
        StampType.MEDICATION -> "×"
        StampType.PAINFUL -> "辛"
        StampType.FUN -> "楽"
        StampType.TANTRUM -> "癇"
        StampType.POO -> "う"
        StampType.PEE -> "し"
        StampType.OUTING -> "外"
        StampType.MEAL -> "食"
        StampType.BATH -> "風"
        StampType.PLAY -> "遊"
        StampType.MEMO -> "メ"
    }

/** 医師に見せる紙面なので、画面の呼び方とは変える */
private val StampType.printLabel: String
    get() = if (this == StampType.MEDICATION) "服薬" else label

/** [month] の睡眠と [types] の記録を1ページの PDF にする。名前や記録の本文は載せない */
fun createGraphPdf(
    cacheDir: File,
    month: LocalDate,
    items: List<TimelineItem>,
    types: Set<StampType>,
): File {
    val file = File(cacheDir, "pdf").apply { mkdirs() }
        .resolve("sleep_%d-%02d.pdf".format(month.year, month.monthValue))
    val document = PdfDocument()
    try {
        val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_HEIGHT, PAGE_WIDTH, 1).create())
        // 共有先の印刷は用紙が縦のままになるので、ページは縦にして中身を回転する
        page.canvas.translate(PAGE_HEIGHT.toFloat(), 0f)
        page.canvas.rotate(90f)
        page.canvas.drawGraph(month, items, types)
        document.finishPage(page)
        file.outputStream().use { document.writeTo(it) }
    } finally {
        document.close()
    }
    return file
}

private fun Canvas.drawGraph(month: LocalDate, items: List<TimelineItem>, types: Set<StampType>) {
    val days = month.lengthOfMonth()
    val right = GRID_LEFT + HOUR_WIDTH * 24
    val bottom = GRID_TOP + DAY_HEIGHT * days

    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    fun label(value: String, x: Float, y: Float, size: Float, align: Paint.Align = Paint.Align.LEFT) {
        text.textSize = size
        text.textAlign = align
        drawText(value, x, y, text)
    }

    label("${month.year}年 ${month.monthValue}月", MARGIN, 36f, 14f)
    label("氏名 ______________________", PAGE_WIDTH - MARGIN, 36f, 11f, Paint.Align.RIGHT)
    for (hour in 0..24 step 3) {
        label("$hour", GRID_LEFT + HOUR_WIDTH * hour, GRID_TOP - 5f, 9f, Paint.Align.CENTER)
    }

    // 方眼が上に見えるように、睡眠を先に塗る
    val sleep = Paint().apply { color = Color.rgb(170, 170, 170) }
    buildSleepIntervals(items, month).forEach { (day, intervals) ->
        val top = GRID_TOP + DAY_HEIGHT * (day - 1)
        intervals.forEach { (start, end) ->
            drawRect(
                GRID_LEFT + HOUR_WIDTH * start / 60,
                top + 2f,
                GRID_LEFT + HOUR_WIDTH * end / 60,
                top + DAY_HEIGHT - 2f,
                sleep,
            )
        }
    }

    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    fun gridLine(x1: Float, y1: Float, x2: Float, y2: Float, gray: Int, width: Float, dotted: Boolean = false) {
        line.color = Color.rgb(gray, gray, gray)
        line.strokeWidth = width
        line.pathEffect = if (dotted) DashPathEffect(floatArrayOf(1f, 2f), 0f) else null
        drawPath(Path().apply { moveTo(x1, y1); lineTo(x2, y2) }, line)
    }
    for (day in 0..days) {
        val y = GRID_TOP + DAY_HEIGHT * day
        gridLine(GRID_LEFT, y, right, y, gray = 150, width = 0.5f)
    }
    for (hour in 0..24) {
        val x = GRID_LEFT + HOUR_WIDTH * hour
        if (hour % 3 == 0) {
            gridLine(x, GRID_TOP, x, bottom, gray = 90, width = 0.8f)
        } else {
            gridLine(x, GRID_TOP, x, bottom, gray = 140, width = 0.5f, dotted = true)
        }
        if (hour < 24) {
            val half = x + HOUR_WIDTH / 2
            gridLine(half, GRID_TOP, half, bottom, gray = 190, width = 0.4f, dotted = true)
        }
    }
    for (day in 1..days) {
        label("$day", GRID_LEFT - 5f, GRID_TOP + DAY_HEIGHT * day - 4f, 9f, Paint.Align.RIGHT)
    }

    fun mark(type: StampType, x: Float, y: Float) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        if (type == StampType.MEDICATION) {
            fill.color = Color.BLACK
            fill.strokeWidth = 1.8f
            drawLine(x - 4.5f, y - 4.5f, x + 4.5f, y + 4.5f, fill)
            drawLine(x - 4.5f, y + 4.5f, x + 4.5f, y - 4.5f, fill)
        } else {
            fill.color = Color.WHITE
            drawCircle(x, y, MARK_RADIUS, fill)
            fill.color = Color.BLACK
            fill.style = Paint.Style.STROKE
            fill.strokeWidth = 0.6f
            drawCircle(x, y, MARK_RADIUS, fill)
            label(type.symbol, x, y + 3f, 8.5f, Paint.Align.CENTER)
        }
    }
    buildGraphMarks(items, month, types).forEach { (day, marks) ->
        val y = GRID_TOP + DAY_HEIGHT * (day - 0.5f)
        val exact = marks.map { GRID_LEFT + HOUR_WIDTH * it.minutes / 60 }
        marks.zip(spreadPositions(exact, MARK_RADIUS * 2, right)).forEach { (mark, x) -> mark(mark.type, x, y) }
    }

    // 凡例と、手書き用の余白
    var legendY = bottom + 15f
    drawRect(MARGIN, legendY - 8f, MARGIN + 16f, legendY, sleep)
    label("睡眠", MARGIN + 20f, legendY, 9f)
    var x = MARGIN + 52f
    StampType.entries.filter { it in types && it !in SLEEP_TYPES }.forEach { type ->
        if (x + 60f > PAGE_WIDTH - MARGIN) {
            x = MARGIN
            legendY += 16f
        }
        mark(type, x + MARK_RADIUS, legendY - 3f)
        label(type.printLabel, x + MARK_RADIUS * 2 + 2f, legendY, 9f)
        x += MARK_RADIUS * 2 + 10f + text.measureText(type.printLabel)
    }
    var y = legendY + 17f
    label("メモ", MARGIN, y, 10f)
    while (y <= PAGE_HEIGHT - 14f) {
        gridLine(MARGIN, y + 4f, PAGE_WIDTH - MARGIN, y + 4f, gray = 170, width = 0.5f)
        y += 16f
    }
}
