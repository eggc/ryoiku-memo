package net.eggc.ryoikumemo.data

import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.Date

private const val TAG = "TimelineRemote"
private const val ITEM_TYPE_STAMP = "stamp"

/** 削除済みの印。古いバージョンのアプリは stamp 以外を表示しないため、削除済みの記録は見えない */
private const val ITEM_TYPE_DELETED = "deleted"

/** サーバー時刻の反映順が前後しても取りこぼさないための重なり */
private const val CURSOR_OVERLAP_MS = 60_000L
private const val BATCH_SIZE = 500
private const val PENDING_WRITES_TIMEOUT_MS = 10_000L

/**
 * サーバーから届いた差分
 *
 * @property cursor サーバーで確認できた最新の更新時刻。キャッシュからの通知では null
 */
data class TimelineChanges(
    val upserts: List<StampItem>,
    val deletedTimestamps: List<Long>,
    val cursor: Long?,
)

class ServerUnavailableException(cause: Throwable? = null) :
    IOException("サーバーに接続できません。通信できる場所でもう一度お試しください", cause)

/** タイムラインの Firestore 読み書き */
class FirestoreTimelineDataSource(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
) {
    val operatorName: String?
        get() = auth.currentUser?.displayName

    private fun timelineCollection(ownerId: String, noteId: String) =
        db.collection("users").document(ownerId).collection("notes").document(noteId).collection("timeline")

    /** cursor より後に更新された記録を購読する。cursor が null の場合は全件 */
    fun observeChanges(ownerId: String, noteId: String, cursor: Long?): Flow<TimelineChanges> = callbackFlow {
        val registration = changesQuery(ownerId, noteId, cursor).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) {
                close(error)
            } else if (snapshot != null) {
                trySend(toChanges(snapshot))
            }
        }
        awaitClose { registration.remove() }
    }.buffer(Channel.UNLIMITED)

    /** [observeChanges] と同じ範囲を1度だけ取得する。サーバーに確認できなければ [ServerUnavailableException] を投げる */
    suspend fun fetchChanges(ownerId: String, noteId: String, cursor: Long?): TimelineChanges = try {
        // 送信中に読むと書き込む前の内容が返ることがあり、端末の記録が古い内容に戻ってしまう
        withTimeoutOrNull(PENDING_WRITES_TIMEOUT_MS) { db.waitForPendingWrites().await() ?: Unit }
            ?: throw ServerUnavailableException()
        toChanges(changesQuery(ownerId, noteId, cursor).get(Source.SERVER).await())
    } catch (e: FirebaseFirestoreException) {
        if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE) throw ServerUnavailableException(e)
        throw e
    }

    private fun changesQuery(ownerId: String, noteId: String, cursor: Long?): Query {
        val collection = timelineCollection(ownerId, noteId)
        if (cursor == null) return collection
        val since = Date((cursor - CURSOR_OVERLAP_MS).coerceAtLeast(0L))
        return collection.whereGreaterThanOrEqualTo("updatedAt", Timestamp(since))
    }

    private fun toChanges(snapshot: QuerySnapshot): TimelineChanges {
        // 送信待ちの書き込みは端末側に反映済みなので除く。
        // REMOVED は送信待ちで条件から外れた場合も含むため、削除とはみなさない
        val documents = snapshot.documentChanges
            .filter { it.type != DocumentChange.Type.REMOVED }
            .map { it.document }
            .filterNot { it.metadata.hasPendingWrites() }

        val cursor = if (snapshot.metadata.isFromCache) {
            null
        } else {
            snapshot.documents
                .filterNot { it.metadata.hasPendingWrites() }
                .mapNotNull { (it.get("updatedAt") as? Timestamp)?.toDate()?.time }
                .maxOrNull() ?: 0L
        }

        return TimelineChanges(
            upserts = documents.mapNotNull { toStamp(it) },
            deletedTimestamps = documents
                .filter { it.getString("itemType") == ITEM_TYPE_DELETED }
                .mapNotNull { it.getLong("timestamp") },
            cursor = cursor,
        )
    }

    private fun toStamp(doc: DocumentSnapshot): StampItem? {
        if (doc.getString("itemType") != ITEM_TYPE_STAMP) return null
        return StampItem(
            timestamp = doc.getLong("timestamp") ?: return null,
            type = StampType.entries.find { it.name == doc.getString("type") } ?: StampType.MEMO,
            note = doc.getString("note") ?: "",
            operatorName = doc.getString("operatorName"),
        )
    }

    // 書き込みはサーバーの応答を待たない。圏外では Firestore が保持して後で送信する

    fun saveStamps(ownerId: String, noteId: String, stamps: List<StampItem>) {
        val timeline = timelineCollection(ownerId, noteId)
        stamps.chunked(BATCH_SIZE).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { stamp ->
                batch.set(
                    timeline.document(stamp.timestamp.toString()),
                    stampMap(ITEM_TYPE_STAMP, stamp.timestamp, stamp.type, stamp.note),
                )
            }
            batch.commit().logFailure("save $ownerId/$noteId")
        }
    }

    fun deleteStamp(ownerId: String, noteId: String, stamp: StampItem) {
        timelineCollection(ownerId, noteId)
            .document(stamp.timestamp.toString())
            .set(stampMap(ITEM_TYPE_DELETED, stamp.timestamp, stamp.type, ""))
            .logFailure("delete $ownerId/$noteId")
    }

    /** 日時の変更は別のドキュメントへの移動になるので、保存と削除を1つの書き込みにまとめる */
    fun replaceStamp(ownerId: String, noteId: String, original: StampItem, updated: StampItem) {
        val timeline = timelineCollection(ownerId, noteId)
        db.batch()
            .set(
                timeline.document(updated.timestamp.toString()),
                stampMap(ITEM_TYPE_STAMP, updated.timestamp, updated.type, updated.note),
            )
            .set(
                timeline.document(original.timestamp.toString()),
                stampMap(ITEM_TYPE_DELETED, original.timestamp, original.type, ""),
            )
            .commit()
            .logFailure("replace $ownerId/$noteId")
    }

    private fun stampMap(itemType: String, timestamp: Long, type: StampType, note: String) = mapOf(
        "itemType" to itemType,
        "timestamp" to timestamp,
        "type" to type.name,
        "note" to note,
        "operatorName" to operatorName,
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    private fun Task<*>.logFailure(action: String) {
        addOnFailureListener { Log.e(TAG, "failed to $action", it) }
    }
}
