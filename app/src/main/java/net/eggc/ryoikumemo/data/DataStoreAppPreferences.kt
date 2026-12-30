package net.eggc.ryoikumemo.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

private const val TAG = "AppPreferences"

/** SharedPreferences に保存していたときの名前。引き継ぐためにキーも同じものを使う */
private const val NAME = "app_prefs"

/** 同じファイルに複数の DataStore を作ると壊れるので、必ずここから取得する */
val Context.appPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = NAME,
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
    produceMigrations = { context -> listOf(SharedPreferencesMigration(context, NAME)) },
)

class DataStoreAppPreferences(private val dataStore: DataStore<Preferences>) : AppPreferences {

    private object Keys {
        val HIDDEN_STAMP_TYPES = stringSetPreferencesKey("hidden_stamp_types")
        val HIDDEN_SHORTCUT_SECTIONS = stringSetPreferencesKey("hidden_shortcut_sections")
        val GRAPH_STAMP_TYPES = stringSetPreferencesKey("graph_stamp_types")
        val GRAPH_ROOM_METRIC = stringPreferencesKey("graph_room_metric")
        val LAST_NOTE_ID = stringPreferencesKey("last_note_id")
        val LAST_NOTE_NAME = stringPreferencesKey("last_note_name")
        val LAST_NOTE_OWNER_ID = stringPreferencesKey("last_note_owner_id")
        val LAST_NOTE_SHARED_ID = stringPreferencesKey("last_note_shared_id")
    }

    override val hiddenStampTypes = observe { it[Keys.HIDDEN_STAMP_TYPES].orEmpty() }
    override val hiddenShortcutSections = observe { it[Keys.HIDDEN_SHORTCUT_SECTIONS].orEmpty() }
    override val graphStampTypes = observe { it[Keys.GRAPH_STAMP_TYPES] }

    override val graphRoomMetric = observe { it[Keys.GRAPH_ROOM_METRIC] }

    override val lastSelectedNote = observe {
        val id = it[Keys.LAST_NOTE_ID]
        val ownerId = it[Keys.LAST_NOTE_OWNER_ID]
        if (id == null || ownerId == null) {
            null
        } else {
            Note(id, it[Keys.LAST_NOTE_NAME].orEmpty(), it[Keys.LAST_NOTE_SHARED_ID], ownerId)
        }
    }

    override suspend fun saveHiddenStampTypes(hiddenStampTypes: Set<String>) =
        write { it[Keys.HIDDEN_STAMP_TYPES] = hiddenStampTypes }

    override suspend fun saveHiddenShortcutSections(hiddenSections: Set<String>) =
        write { it[Keys.HIDDEN_SHORTCUT_SECTIONS] = hiddenSections }

    override suspend fun saveGraphStampTypes(stampTypes: Set<String>) =
        write { it[Keys.GRAPH_STAMP_TYPES] = stampTypes }

    override suspend fun saveGraphRoomMetric(metric: String?) = write {
        if (metric == null) it.remove(Keys.GRAPH_ROOM_METRIC) else it[Keys.GRAPH_ROOM_METRIC] = metric
    }

    override suspend fun saveLastSelectedNote(note: Note) = write {
        it[Keys.LAST_NOTE_ID] = note.id
        it[Keys.LAST_NOTE_NAME] = note.name
        it[Keys.LAST_NOTE_OWNER_ID] = note.ownerId
        if (note.sharedId == null) {
            it.remove(Keys.LAST_NOTE_SHARED_ID)
        } else {
            it[Keys.LAST_NOTE_SHARED_ID] = note.sharedId
        }
    }

    private fun <T> observe(read: (Preferences) -> T): Flow<T> = dataStore.data
        .catch { e ->
            if (e !is IOException) throw e
            Log.e(TAG, "failed to read", e)
            emit(emptyPreferences())
        }
        .map(read)
        .distinctUntilChanged()

    // 設定を保存できなくても記録は続けられるので、アプリを止めない
    private suspend fun write(block: (MutablePreferences) -> Unit) {
        try {
            dataStore.edit { block(it) }
        } catch (e: IOException) {
            Log.e(TAG, "failed to write", e)
        }
    }
}
