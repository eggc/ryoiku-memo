package net.eggc.ryoikumemo.ui.feature.stamp

import net.eggc.ryoikumemo.data.StampItem
import net.eggc.ryoikumemo.data.StampType
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs

/** 選ぶと、この内容と日時が入った状態で編集画面を開く */
data class StampShortcut(
    val type: StampType,
    val note: String,
    val timestamp: Long,
    /** 日時が今ではなく、過去の記録の時刻に合わせてある */
    val hasPresetTime: Boolean = true,
)

data class StampShortcuts(
    val lastWeek: List<StampShortcut> = emptyList(),
    val frequent: List<StampShortcut> = emptyList(),
)

/** カスタマイズでまとめて非表示にできる単位 */
enum class ShortcutSection { LAST_WEEK, FREQUENT }

const val FREQUENT_DAYS = 30L
private const val FREQUENT_MIN_COUNT = 2
private const val FREQUENT_LIMIT = 5
private const val USUAL_TIME_RANGE_MINUTES = 30
private const val USUAL_TIME_PERCENT = 80
private const val DAY_MINUTES = 24 * 60

/** 多くが同じ時間帯に記録されていれば、その時刻を返す。[times] は新しい順でなくてよい */
private fun usualTime(times: List<LocalTime>): LocalTime? {
    val base = times.first().toSecondOfDay() / 60
    // 日付をまたぐ時刻も近いと扱えるように、基準との差を -12 時間から 12 時間にそろえる
    val offsets = times
        .map { (it.toSecondOfDay() / 60 - base + DAY_MINUTES * 3 / 2) % DAY_MINUTES - DAY_MINUTES / 2 }
        .sorted()
    val median = (offsets[(offsets.size - 1) / 2] + offsets[offsets.size / 2]) / 2
    val nearCount = offsets.count { abs(it - median) <= USUAL_TIME_RANGE_MINUTES }
    if (nearCount * 100 < offsets.size * USUAL_TIME_PERCENT) return null
    return LocalTime.ofSecondOfDay(Math.floorMod(base + median, DAY_MINUTES) * 60L)
}

fun buildStampShortcuts(
    items: List<StampItem>,
    now: LocalDateTime,
    hiddenTypes: Set<String>,
    zone: ZoneId = ZoneId.systemDefault(),
): StampShortcuts {
    fun Long.toDateTime() = LocalDateTime.ofInstant(Instant.ofEpochMilli(this), zone)
    fun LocalDateTime.toMillis() = atZone(zone).toInstant().toEpochMilli()

    val today: LocalDate = now.toLocalDate()
    val nowMillis = now.toMillis()
    val usedTimestamps = items.map { it.timestamp }.toSet()
    // 記録は日時で識別するため、同じ日時だと上書きしてしまう
    fun unused(timestamp: Long) = generateSequence(timestamp) { it + 1 }.first { it !in usedTimestamps }

    // メモは毎回内容が違うので候補にしない
    val candidates = items.filter { it.type != StampType.MEMO && it.type.name !in hiddenTypes }

    val lastWeek = candidates
        .filter { it.timestamp.toDateTime().toLocalDate() == today.minusWeeks(1) }
        .sortedBy { it.timestamp }
        .map {
            val sameTimeToday = today.atTime(it.timestamp.toDateTime().toLocalTime()).toMillis()
            StampShortcut(it.type, it.note, unused(sameTimeToday))
        }

    val from = today.minusDays(FREQUENT_DAYS).atStartOfDay().toMillis()
    val frequent = candidates
        .filter { it.note.isNotBlank() && it.timestamp in from..nowMillis }
        .groupBy { it.type to it.note }
        .filterValues { it.size >= FREQUENT_MIN_COUNT }
        .entries
        .sortedWith(
            compareByDescending<Map.Entry<Pair<StampType, String>, List<StampItem>>> { it.value.size }
                .thenByDescending { entry -> entry.value.maxOf { it.timestamp } }
        )
        .take(FREQUENT_LIMIT)
        .map { (key, records) ->
            val time = usualTime(records.map { it.timestamp.toDateTime().toLocalTime() })
            val timestamp = time?.let { today.atTime(it).toMillis() } ?: nowMillis
            StampShortcut(key.first, key.second, unused(timestamp), hasPresetTime = time != null)
        }

    return StampShortcuts(lastWeek, frequent)
}
