package net.eggc.ryoikumemo.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity

/** ノートごとの同期済み位置 */
@Entity(
    tableName = "timeline_cursors",
    primaryKeys = ["owner_id", "note_id"]
)
data class TimelineCursorEntity(
    @ColumnInfo(name = "owner_id")
    val ownerId: String,
    @ColumnInfo(name = "note_id")
    val noteId: String,
    @ColumnInfo(name = "last_updated_at")
    val lastUpdatedAt: Long,
)
