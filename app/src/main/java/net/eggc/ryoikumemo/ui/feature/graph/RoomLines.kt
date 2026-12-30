package net.eggc.ryoikumemo.ui.feature.graph

import net.eggc.ryoikumemo.data.RoomClimateDay
import net.eggc.ryoikumemo.data.RoomReading
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.floor

/** 計測がこれより長く途切れていたら、線をつながない */
private const val MAX_GAP_MINUTES = 120

enum class RoomMetric(val label: String, val unit: String, val valueOf: (RoomReading) -> Double) {
    TEMPERATURE("室温", "℃", RoomReading::temperature),
    HUMIDITY("湿度", "%", RoomReading::humidity),
}

/** [level] は月の下限を 0、上限を 1 とした高さ */
data class RoomPoint(val minutes: Int, val level: Float)

/** [segments] は日ごとの折れ線。計測が途切れたところで分ける */
data class RoomLines(val min: Int, val max: Int, val segments: Map<Int, List<List<RoomPoint>>>)

/** 日どうしを比べられるように、上限と下限は月で揃える。計測がなければ null */
fun buildRoomLines(days: List<RoomClimateDay>, month: LocalDate, metric: RoomMetric): RoomLines? {
    val daysInMonth = days.filter {
        it.date.year == month.year && it.date.month == month.month && it.readings.isNotEmpty()
    }
    if (daysInMonth.isEmpty()) return null

    val values = daysInMonth.flatMap { day -> day.readings.map(metric.valueOf) }
    val min = floor(values.min()).toInt()
    val max = ceil(values.max()).toInt().coerceAtLeast(min + 1)

    val segments = daysInMonth.associate { day ->
        val points = day.readings
            .map { reading ->
                val level = (metric.valueOf(reading) - min) / (max - min)
                RoomPoint(reading.time.hour * 60 + reading.time.minute, level.toFloat())
            }
            .sortedBy { it.minutes }
        day.date.dayOfMonth to splitAtGaps(points)
    }
    return RoomLines(min, max, segments)
}

private fun splitAtGaps(points: List<RoomPoint>): List<List<RoomPoint>> {
    val segments = mutableListOf<MutableList<RoomPoint>>()
    points.forEach { point ->
        val last = segments.lastOrNull()
        if (last == null || point.minutes - last.last().minutes > MAX_GAP_MINUTES) {
            segments.add(mutableListOf(point))
        } else {
            last.add(point)
        }
    }
    return segments
}
