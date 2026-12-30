package net.eggc.ryoikumemo.data

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalTime

/** 温湿度計の1回の計測。露点から後ろは、計測器が出さなければ null */
data class RoomReading(
    val time: LocalTime,
    val temperature: Double,
    val humidity: Double,
    val dewPoint: Double? = null,
    val vaporPressureDeficit: Double? = null,
    val absoluteHumidity: Double? = null,
)

data class RoomClimateDay(val date: LocalDate, val readings: List<RoomReading>)

interface RoomClimateRepository {
    fun getMonthFlow(ownerId: String, noteId: String, month: LocalDate): Flow<List<RoomClimateDay>>

    /** 同じ日の計測がすでにあれば、時刻ごとに合わせる */
    suspend fun save(ownerId: String, noteId: String, days: List<RoomClimateDay>)
}
