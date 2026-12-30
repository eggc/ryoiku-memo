package net.eggc.ryoikumemo.data

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** [hour] 時ちょうどの値として扱う、温湿度計の計測 */
data class RoomReading(val hour: Int, val temperature: Double, val humidity: Double)

data class RoomClimateDay(val date: LocalDate, val readings: List<RoomReading>)

interface RoomClimateRepository {
    fun getMonthFlow(ownerId: String, noteId: String, month: LocalDate): Flow<List<RoomClimateDay>>

    /** 同じ日の計測がすでにあれば、時ごとに合わせる */
    suspend fun save(ownerId: String, noteId: String, days: List<RoomClimateDay>)
}
