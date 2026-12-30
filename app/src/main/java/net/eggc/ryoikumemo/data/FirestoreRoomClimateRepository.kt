package net.eggc.ryoikumemo.data

import android.util.Log
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.YearMonth

private const val TAG = "RoomClimateRepository"
private const val TEMPERATURE = "t"
private const val HUMIDITY = "h"
private const val SAVE_TIMEOUT_MS = 10_000L

/**
 * 読み書きの回数を抑えるため、1か月分を1つのドキュメントに保存する。
 * 値は t（室温）と h（湿度）に分け、日と時をキーにする。配列にすると、重なる期間を取り込んだときに時ごとに合わせられない。
 */
class FirestoreRoomClimateRepository(private val db: FirebaseFirestore) : RoomClimateRepository {

    private fun document(ownerId: String, noteId: String, month: YearMonth) =
        db.collection("users").document(ownerId).collection("notes").document(noteId)
            .collection("room_climate").document(month.toString())

    override fun getMonthFlow(ownerId: String, noteId: String, month: LocalDate): Flow<List<RoomClimateDay>> =
        callbackFlow {
            val yearMonth = YearMonth.from(month)
            val subscription = document(ownerId, noteId, yearMonth).addSnapshotListener { snapshot, error ->
                if (error != null) Log.e(TAG, "Failed to observe room climate", error)
                trySend(snapshot?.let { toDays(it, yearMonth) }.orEmpty())
            }
            awaitClose { subscription.remove() }
        }

    override suspend fun save(ownerId: String, noteId: String, days: List<RoomClimateDay>) {
        val batch = db.batch()
        days.groupBy { YearMonth.from(it.date) }.forEach { (month, daysOfMonth) ->
            val data = mapOf(
                TEMPERATURE to toMap(daysOfMonth, RoomReading::temperature),
                HUMIDITY to toMap(daysOfMonth, RoomReading::humidity),
            )
            batch.set(document(ownerId, noteId, month), data, SetOptions.merge())
        }
        val commit = batch.commit()
        // 圏外では Firestore が保持して後で送信するので、待ち続けない
        withTimeoutOrNull(SAVE_TIMEOUT_MS) { commit.await() }
    }

    private fun toMap(days: List<RoomClimateDay>, valueOf: (RoomReading) -> Double) = days.associate { day ->
        day.date.dayOfMonth.toString() to day.readings.associate { it.hour.toString() to valueOf(it) }
    }

    private fun toDays(document: DocumentSnapshot, month: YearMonth): List<RoomClimateDay> =
        (1..month.lengthOfMonth()).mapNotNull { day ->
            fun values(field: String) = (document.get(field) as? Map<*, *>)?.get(day.toString()) as? Map<*, *>
            val temperatures = values(TEMPERATURE) ?: return@mapNotNull null
            val humidities = values(HUMIDITY) ?: return@mapNotNull null
            val readings = (0..23).mapNotNull { hour ->
                RoomReading(
                    hour = hour,
                    temperature = (temperatures[hour.toString()] as? Number)?.toDouble() ?: return@mapNotNull null,
                    humidity = (humidities[hour.toString()] as? Number)?.toDouble() ?: return@mapNotNull null,
                )
            }
            RoomClimateDay(month.atDay(day), readings)
        }
}
