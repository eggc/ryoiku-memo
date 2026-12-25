package net.eggc.ryoikumemo.ui.feature.graph

import net.eggc.ryoikumemo.data.StampItem
import net.eggc.ryoikumemo.data.StampType
import net.eggc.ryoikumemo.data.TimelineItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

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
