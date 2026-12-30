package net.eggc.ryoikumemo

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import net.eggc.ryoikumemo.data.AppPreferences
import net.eggc.ryoikumemo.data.AuthRepository
import net.eggc.ryoikumemo.data.CsvExportManager
import net.eggc.ryoikumemo.data.CsvImportManager
import net.eggc.ryoikumemo.data.DataStoreAppPreferences
import net.eggc.ryoikumemo.data.FirebaseAuthRepository
import net.eggc.ryoikumemo.data.FirestoreMemoRepository
import net.eggc.ryoikumemo.data.FirestoreNoteRepository
import net.eggc.ryoikumemo.data.FirestoreRoomClimateRepository
import net.eggc.ryoikumemo.data.FirestoreTaskRepository
import net.eggc.ryoikumemo.data.FirestoreTimelineDataSource
import net.eggc.ryoikumemo.data.MemoRepository
import net.eggc.ryoikumemo.data.NoteRepository
import net.eggc.ryoikumemo.data.NoteSession
import net.eggc.ryoikumemo.data.RoomClimateRepository
import net.eggc.ryoikumemo.data.SwitchBotImportManager
import net.eggc.ryoikumemo.data.SyncedTimelineRepository
import net.eggc.ryoikumemo.data.TaskRepository
import net.eggc.ryoikumemo.data.TimelineRepository
import net.eggc.ryoikumemo.data.appPreferencesDataStore
import net.eggc.ryoikumemo.data.local.RyoikuMemoDatabase
import net.eggc.ryoikumemo.data.local.TimelineLocalDataSource
import java.io.File

/** アプリ全体で1つだけ持つもの。ViewModel にはここから必要なものだけを渡す */
class AppContainer(context: Context) {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val database = RyoikuMemoDatabase.getInstance(context)

    val cacheDir: File = context.cacheDir

    val appPreferences: AppPreferences = DataStoreAppPreferences(context.appPreferencesDataStore)
    val authRepository: AuthRepository = FirebaseAuthRepository(Firebase.auth)
    val noteRepository: NoteRepository = FirestoreNoteRepository(Firebase.firestore, Firebase.auth)
    val taskRepository: TaskRepository = FirestoreTaskRepository(Firebase.firestore)
    val memoRepository: MemoRepository = FirestoreMemoRepository(Firebase.firestore)
    val roomClimateRepository: RoomClimateRepository = FirestoreRoomClimateRepository(Firebase.firestore)
    val timelineRepository: TimelineRepository = SyncedTimelineRepository(
        FirestoreTimelineDataSource(Firebase.firestore, Firebase.auth),
        TimelineLocalDataSource(database.timelineStampDao(), database.timelineCursorDao()),
        applicationScope,
    )

    val noteSession = NoteSession(authRepository, noteRepository, appPreferences)
    val csvExportManager = CsvExportManager(context, timelineRepository)
    val csvImportManager = CsvImportManager(context, timelineRepository)
    val switchBotImportManager = SwitchBotImportManager(context, roomClimateRepository)
}
