package net.eggc.ryoikumemo.data

import kotlinx.coroutines.flow.Flow

data class Memo(
    val id: String,
    val title: String,
    val body: String,
    val updatedAt: Long,
)

interface MemoRepository {
    /** 更新が新しい順に流す */
    fun getMemosFlow(ownerId: String, noteId: String): Flow<List<Memo>>

    /** [memoId] が null なら新しく作り、保存したメモの ID を返す */
    fun saveMemo(ownerId: String, noteId: String, memoId: String?, title: String, body: String): String

    fun deleteMemo(ownerId: String, noteId: String, memoId: String)
}
