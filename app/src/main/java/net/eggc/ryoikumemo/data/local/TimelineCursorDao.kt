package net.eggc.ryoikumemo.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface TimelineCursorDao {
    @Query("SELECT last_updated_at FROM timeline_cursors WHERE owner_id = :ownerId AND note_id = :noteId")
    suspend fun get(ownerId: String, noteId: String): Long?

    @Upsert
    suspend fun upsert(cursor: TimelineCursorEntity)
}
