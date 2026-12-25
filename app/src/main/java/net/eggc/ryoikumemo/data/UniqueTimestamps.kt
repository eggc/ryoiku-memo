package net.eggc.ryoikumemo.data

/**
 * 内容の違う記録が同じ日時にならないように、後の記録を1ミリ秒ずつずらす。
 * 内容まで同じ記録は1件にまとめる。
 */
fun assignUniqueTimestamps(stamps: List<StampItem>): List<StampItem> {
    val used = mutableMapOf<Long, StampItem>()
    stamps.forEach { stamp ->
        var candidate = stamp
        while (used[candidate.timestamp]?.let { it != candidate } == true) {
            candidate = candidate.copy(timestamp = candidate.timestamp + 1)
        }
        used[candidate.timestamp] = candidate
    }
    return used.values.toList()
}
