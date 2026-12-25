package net.eggc.ryoikumemo.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TimelineStampEntity::class,
        TimelineCursorEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class RyoikuMemoDatabase : RoomDatabase() {
    abstract fun timelineStampDao(): TimelineStampDao
    abstract fun timelineCursorDao(): TimelineCursorDao

    companion object {
        @Volatile
        private var instance: RyoikuMemoDatabase? = null

        fun getInstance(context: Context): RyoikuMemoDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RyoikuMemoDatabase::class.java,
                    "ryoiku_memo.db",
                )
                    // 中身は Firestore から取り直せるので、定義を変えたら作り直す
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
