package net.eggc.ryoikumemo.data

import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

private const val TAG = "RoomClimateRepository"

private const val BATCH_SIZE = 100
private const val SAVE_TIMEOUT_MS = 10_000L
private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm")

/** 読み書きの回数を抑えるため、1日分を1つのドキュメントに保存する */
class FirestoreRoomClimateRepository(private val db: FirebaseFirestore) : RoomClimateRepository {

    private fun collection(ownerId: String, noteId: String) =
        db.collection("users").document(ownerId).collection("notes").document(noteId).collection("room_climate")

    override fun getMonthFlow(ownerId: String, noteId: String, month: LocalDate): Flow<List<RoomClimateDay>> {
        val first = month.withDayOfMonth(1)
        return callbackFlow {
            val subscription = collection(ownerId, noteId)
                .whereGreaterThanOrEqualTo("date", first.toString())
                .whereLessThan("date", first.plusMonths(1).toString())
                .addSnapshotListener { snapshot, error ->
                    if (error != null) Log.e(TAG, "Failed to observe room climate", error)
                    trySend(snapshot?.documents.orEmpty())
                }
            awaitClose { subscription.remove() }
        }.map { documents -> documents.mapNotNull(::toDayOrNull) }.flowOn(Dispatchers.Default)
    }

    override suspend fun save(ownerId: String, noteId: String, days: List<RoomClimateDay>) {
        val commits = days.chunked(BATCH_SIZE).map { chunk ->
            val batch = db.batch()
            chunk.forEach { day ->
                val data = mapOf(
                    "date" to day.date.toString(),
                    "data" to day.readings.associate { it.time.format(TIME_FORMAT) to toMap(it) },
                )
                batch.set(collection(ownerId, noteId).document(day.date.toString()), data, SetOptions.merge())
            }
            batch.commit()
        }
        // 圏外では Firestore が保持して後で送信するので、待ち続けない
        withTimeoutOrNull(SAVE_TIMEOUT_MS) { Tasks.whenAll(commits).await() }
    }

    private fun toMap(reading: RoomReading): Map<String, Double> = listOfNotNull(
        "t" to reading.temperature,
        "h" to reading.humidity,
        reading.dewPoint?.let { "d" to it },
        reading.vaporPressureDeficit?.let { "v" to it },
        reading.absoluteHumidity?.let { "a" to it },
    ).toMap()

    private fun toDayOrNull(document: DocumentSnapshot): RoomClimateDay? = try {
        toDay(document)
    } catch (e: DateTimeParseException) {
        Log.e(TAG, "Failed to read room climate", e)
        null
    }

    private fun toDay(document: DocumentSnapshot): RoomClimateDay? {
        val data = document.get("data") as? Map<*, *> ?: return null
        val readings = data.mapNotNull { (time, values) ->
            fun number(key: String) = ((values as? Map<*, *>)?.get(key) as? Number)?.toDouble()
            RoomReading(
                time = LocalTime.parse(time.toString(), TIME_FORMAT),
                temperature = number("t") ?: return@mapNotNull null,
                humidity = number("h") ?: return@mapNotNull null,
                dewPoint = number("d"),
                vaporPressureDeficit = number("v"),
                absoluteHumidity = number("a"),
            )
        }
        return RoomClimateDay(LocalDate.parse(document.id), readings.sortedBy { it.time })
    }
}
