package net.eggc.ryoikumemo.data

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface TimelineRepository {
    fun getTimelineItemsForMonthFlow(ownerId: String, noteId: String, dateInMonth: LocalDate): Flow<List<TimelineItem>>
    /** サーバーの最新の内容を反映した全件を、日時の古い順に返す。サーバーに確認できなければ例外を投げる */
    suspend fun getAllStampItems(ownerId: String, noteId: String): List<StampItem>
    suspend fun getStampItemsSince(ownerId: String, noteId: String, fromTimestamp: Long): List<StampItem>
    suspend fun getStampItem(ownerId: String, noteId: String, timestamp: Long): StampItem?
    suspend fun getStampNoteSuggestions(ownerId: String, noteId: String, type: StampType): List<String>
    suspend fun saveStamp(ownerId: String, noteId: String, stampType: StampType, note: String, timestamp: Long = System.currentTimeMillis())
    /** 記録を書き換える。日時を変えても、途中の失敗で元の記録だけが消えることはない */
    suspend fun updateStamp(ownerId: String, noteId: String, original: StampItem, note: String, timestamp: Long)
    suspend fun saveStamps(ownerId: String, noteId: String, stamps: List<StampItem>)
    suspend fun deleteTimelineItem(ownerId: String, noteId: String, item: TimelineItem)
}
