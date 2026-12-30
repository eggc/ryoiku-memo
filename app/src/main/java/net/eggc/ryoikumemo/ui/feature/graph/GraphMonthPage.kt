package net.eggc.ryoikumemo.ui.feature.graph

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import net.eggc.ryoikumemo.data.RoomClimateDay
import net.eggc.ryoikumemo.data.StampType
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import net.eggc.ryoikumemo.data.TimelineItem

@Composable
fun GraphMonthPage(
    items: Flow<List<TimelineItem>?>,
    month: LocalDate,
    selectedTypes: Set<StampType>,
    roomClimate: Flow<List<RoomClimateDay>?>,
    roomMetric: RoomMetric?,
) {
    val timelineItems by items.collectAsState(initial = null)

    val sleepData = remember(timelineItems) { buildSleepIntervals(timelineItems ?: emptyList(), month) }

    val marks = remember(timelineItems, selectedTypes) {
        buildGraphMarks(timelineItems ?: emptyList(), month, selectedTypes)
    }

    val roomDays by roomClimate.collectAsState(initial = null)
    val roomLines = remember(roomDays, roomMetric) {
        roomMetric?.let { buildRoomLines(roomDays.orEmpty(), month, it) }
    }

    val yAxisLabelWidth = 30.dp
    val rightPadding = 20.dp
    val headerHeight = 30.dp
    val bottomPadding = 30.dp
    val dayHeight = 48.dp

    if (timelineItems == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            if (roomMetric != null && roomDays != null) {
                Text(
                    text = roomLines?.let { "${roomMetric.label} ${it.min}〜${it.max}${roomMetric.unit}" }
                        ?: "この月の${roomMetric.label}のデータはありません",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            SleepChartHeader(yAxisLabelWidth, rightPadding, headerHeight)
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                SleepChartBody(
                    sleepData = sleepData,
                    marks = marks,
                    roomSegments = roomLines?.segments.orEmpty(),
                    month = month,
                    yAxisLabelWidth = yAxisLabelWidth,
                    rightPadding = rightPadding,
                    bottomPadding = bottomPadding,
                    dayHeight = dayHeight
                )
            }
        }
    }
}

@Composable
private fun SleepChartHeader(yAxisLabelWidth: Dp, rightPadding: Dp, headerHeight: Dp) {
    val textColor = MaterialTheme.colorScheme.onSurface
    Canvas(modifier = Modifier
        .fillMaxWidth()
        .height(headerHeight)
        .padding(horizontal = 8.dp)
    ) {
        val canvasWidth = size.width
        val graphWidth = canvasWidth - yAxisLabelWidth.toPx() - rightPadding.toPx()

        for (i in 0..24 step 3) {
            val x = yAxisLabelWidth.toPx() + (i.toFloat() / 24f) * graphWidth
            drawContext.canvas.nativeCanvas.drawText(
                "$i:00",
                x,
                headerHeight.toPx() - 10f,
                android.graphics.Paint().apply {
                    textSize = 30f
                    textAlign = android.graphics.Paint.Align.CENTER
                    color = textColor.toArgb()
                }
            )
        }
    }
}

@Composable
private fun SleepChartBody(
    sleepData: Map<Int, List<Pair<Float, Float>>>,
    marks: Map<Int, List<GraphMark>>,
    roomSegments: Map<Int, List<List<RoomPoint>>>,
    month: LocalDate,
    yAxisLabelWidth: Dp,
    rightPadding: Dp,
    bottomPadding: Dp,
    dayHeight: Dp
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val primaryColor = MaterialTheme.colorScheme.primary
    val roomLineColor = MaterialTheme.colorScheme.error
    val daysInMonth = month.lengthOfMonth()
    val totalCanvasHeight = (dayHeight * daysInMonth) + bottomPadding
    val markBackground = MaterialTheme.colorScheme.surface
    val painters = StampType.entries.associateWith { rememberVectorPainter(it.icon) }

    Canvas(modifier = Modifier
        .fillMaxWidth()
        .height(totalCanvasHeight)
        .padding(8.dp)) {
        val canvasWidth = size.width
        val graphWidth = canvasWidth - yAxisLabelWidth.toPx() - rightPadding.toPx()
        val dayHeightPx = dayHeight.toPx()

        // Draw grid lines
        // Horizontal lines
        for (i in 1..daysInMonth) {
            val y = i * dayHeightPx
            drawLine(
                color = Color.LightGray,
                start = Offset(yAxisLabelWidth.toPx(), y),
                end = Offset(yAxisLabelWidth.toPx() + graphWidth, y),
                strokeWidth = 1f
            )
        }
        // Vertical lines
        for (i in 0..24 step 3) {
            val x = yAxisLabelWidth.toPx() + (i.toFloat() / 24f) * graphWidth
            drawLine(
                color = Color.LightGray,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 1f
            )
        }

        // Y-Axis labels (days)
        for (i in 1..daysInMonth) {
            drawContext.canvas.nativeCanvas.drawText(
                "$i",
                0f,
                i * dayHeightPx,
                android.graphics.Paint().apply {
                    textSize = 30f
                    color = textColor.toArgb()
                }
            )
        }

        // Draw sleep data
        sleepData.forEach { (day, intervals) ->
            intervals.forEach { (startMinutes, endMinutes) ->
                val startX = yAxisLabelWidth.toPx() + (startMinutes / (24 * 60)) * graphWidth
                val endX = yAxisLabelWidth.toPx() + (endMinutes / (24 * 60)) * graphWidth
                val y = day * dayHeightPx

                // Draw line
                drawLine(
                    color = primaryColor,
                    start = Offset(startX, y),
                    end = Offset(endX, y),
                    strokeWidth = 72f
                )
            }
        }

        // 睡眠の帯の上でも見えるように、背景色で縁取る
        val roomLineHeight = dayHeightPx * 0.8f
        roomSegments.forEach { (day, segments) ->
            segments.forEach { points ->
                val offsets = points.map {
                    Offset(
                        x = yAxisLabelWidth.toPx() + (it.minutes / (24f * 60)) * graphWidth,
                        y = day * dayHeightPx + (0.5f - it.level) * roomLineHeight,
                    )
                }
                listOf(markBackground to 4.dp, roomLineColor to 2.dp).forEach { (color, width) ->
                    if (offsets.size == 1) {
                        drawCircle(color = color, radius = width.toPx(), center = offsets.first())
                    } else {
                        val path = Path().apply {
                            moveTo(offsets.first().x, offsets.first().y)
                            offsets.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        drawPath(path, color, style = Stroke(width.toPx(), join = StrokeJoin.Round))
                    }
                }
            }
        }

        // 線の上でも見分けられるように、丸い下地を敷いてアイコンを描く
        val iconSize = 16.dp.toPx()
        marks.forEach { (day, dayMarks) ->
            val exactPositions = dayMarks.map { yAxisLabelWidth.toPx() + (it.minutes / (24f * 60)) * graphWidth }
            val positions = spreadPositions(exactPositions, iconSize * 1.2f, yAxisLabelWidth.toPx() + graphWidth)
            dayMarks.zip(positions).forEach { (mark, x) ->
                val y = day * dayHeightPx
                drawCircle(color = markBackground, radius = iconSize * 0.7f, center = Offset(x, y))
                translate(left = x - iconSize / 2, top = y - iconSize / 2) {
                    with(painters.getValue(mark.type)) {
                        draw(size = Size(iconSize, iconSize), colorFilter = ColorFilter.tint(textColor))
                    }
                }
            }
        }
    }
}
