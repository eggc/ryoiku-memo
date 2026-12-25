package net.eggc.ryoikumemo.ui.feature.graph

import net.eggc.ryoikumemo.data.StampItem
import net.eggc.ryoikumemo.data.StampType
import net.eggc.ryoikumemo.data.TimelineItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** 睡眠と起床は線で描くので、アイコンの対象にしない */
val SLEEP_TYPES = setOf(StampType.SLEEP, StampType.WAKE_UP)

data class GraphMark(val type: StampType, val minutes: Int)

/** グラフに重ねるアイコンを、日ごとにまとめる */
fun buildGraphMarks(
    items: List<TimelineItem>,
    month: LocalDate,
    selectedTypes: Set<StampType>,
    zone: ZoneId = ZoneId.systemDefault(),
): Map<Int, List<GraphMark>> {
    return items.filterIsInstance<StampItem>()
        .filter { it.type in selectedTypes && it.type !in SLEEP_TYPES }
        .sortedBy { it.timestamp }
        .map { it.type to Instant.ofEpochMilli(it.timestamp).atZone(zone) }
        .filter { (_, time) -> time.year == month.year && time.month == month.month }
        .groupBy(
            keySelector = { (_, time) -> time.dayOfMonth },
            valueTransform = { (type, time) -> GraphMark(type, time.hour * 60 + time.minute) },
        )
}

/**
 * 重なって隠れないように、[positions] を [minGap] 以上離す。
 * [positions] は昇順。[max] を超える分は左に詰める。
 */
fun spreadPositions(positions: List<Float>, minGap: Float, max: Float): List<Float> {
    val result = positions.toMutableList()
    for (i in 1 until result.size) {
        result[i] = maxOf(result[i], result[i - 1] + minGap)
    }
    var limit = max
    for (i in result.indices.reversed()) {
        result[i] = minOf(result[i], limit)
        limit = result[i] - minGap
    }
    return result
}

/**
 * 日ごとの眠っていた区間を、0時からの分で返す。
 * 起床の記録が無い睡眠はその日の終わりまで、睡眠の記録が無い起床は0時からとする。
 */
fun buildSleepIntervals(
    items: List<TimelineItem>,
    month: LocalDate,
    zone: ZoneId = ZoneId.systemDefault(),
): Map<Int, List<Pair<Float, Float>>> {
    fun minutes(time: ZonedDateTime) = (time.hour * 60 + time.minute).toFloat()
    val endOfDay = (24 * 60 - 1).toFloat()

    return items.filterIsInstance<StampItem>()
        .filter { it.type in SLEEP_TYPES }
        .sortedBy { it.timestamp }
        .map { it.type to Instant.ofEpochMilli(it.timestamp).atZone(zone) }
        .filter { (_, time) -> time.year == month.year && time.month == month.month }
        .groupBy { (_, time) -> time.dayOfMonth }
        .mapValues { (_, dayItems) ->
            val intervals = mutableListOf<Pair<Float, Float>>()
            var start: Float? = null
            for ((type, time) in dayItems) {
                if (type == StampType.SLEEP) {
                    start?.let { intervals.add(it to endOfDay) }
                    start = minutes(time)
                } else {
                    intervals.add((start ?: 0f) to minutes(time))
                    start = null
                }
            }
            start?.let { intervals.add(it to endOfDay) }
            intervals
        }
}
