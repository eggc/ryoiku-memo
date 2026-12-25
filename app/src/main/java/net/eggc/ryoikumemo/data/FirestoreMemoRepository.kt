package net.eggc.ryoikumemo.data

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

private const val TAG = "FirestoreMemoRepository"

/** 圏外でも画面が止まらないように、書き込みはサーバーの応答を待たない */
class FirestoreMemoRepository(
    private val db: FirebaseFirestore
) : MemoRepository {

    private fun memoCollection(ownerId: String, noteId: String) =
        db.collection("users").document(ownerId).collection("notes").document(noteId).collection("memos")

    override fun getMemosFlow(ownerId: String, noteId: String): Flow<List<Memo>> = callbackFlow {
        val subscription = memoCollection(ownerId, noteId)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Failed to observe memos", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val memos = snapshot?.documents?.map { doc ->
                    Memo(
                        id = doc.id,
                        title = doc.getString("title") ?: "",
                        body = doc.getString("body") ?: "",
                        updatedAt = doc.getLong("updatedAt") ?: 0L,
                    )
                }
                trySend(memos ?: emptyList())
            }
        awaitClose { subscription.remove() }
    }

    override fun saveMemo(ownerId: String, noteId: String, memoId: String?, title: String, body: String): String {
        val collection = memoCollection(ownerId, noteId)
        val document = if (memoId == null) collection.document() else collection.document(memoId)
        document.set(mapOf("title" to title, "body" to body, "updatedAt" to System.currentTimeMillis()))
            .addOnFailureListener { Log.e(TAG, "Failed to save memo", it) }
        return document.id
    }

    override fun deleteMemo(ownerId: String, noteId: String, memoId: String) {
        memoCollection(ownerId, noteId).document(memoId).delete()
            .addOnFailureListener { Log.e(TAG, "Failed to delete memo", it) }
    }
}
