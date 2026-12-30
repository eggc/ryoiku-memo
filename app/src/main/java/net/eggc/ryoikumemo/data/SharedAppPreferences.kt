package net.eggc.ryoikumemo.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** 保存した変更を他の画面に流すため、アプリ全体で1つだけ作る */
class SharedAppPreferences(context: Context) : AppPreferences {

    private val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
    private val revision = MutableStateFlow(0)

    private fun <T> observe(read: SharedPreferences.() -> T): Flow<T> =
        revision.map { prefs.read() }.distinctUntilChanged()

    private fun write(block: SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(block).apply()
        revision.update { it + 1 }
    }

    override val hiddenStampTypes = observe { getStringSet("hidden_stamp_types", null)?.toSet().orEmpty() }
    override val hiddenShortcutSections = observe { getStringSet("hidden_shortcut_sections", null)?.toSet().orEmpty() }
    override val graphStampTypes = observe { getStringSet("graph_stamp_types", null)?.toSet() }

    override val lastSelectedNote = observe {
        val id = getString("last_note_id", null)
        val ownerId = getString("last_note_owner_id", null)
        if (id == null || ownerId == null) {
            null
        } else {
            Note(id, getString("last_note_name", null).orEmpty(), getString("last_note_shared_id", null), ownerId)
        }
    }

    override suspend fun saveHiddenStampTypes(hiddenStampTypes: Set<String>) =
        write { putStringSet("hidden_stamp_types", hiddenStampTypes) }

    override suspend fun saveHiddenShortcutSections(hiddenSections: Set<String>) =
        write { putStringSet("hidden_shortcut_sections", hiddenSections) }

    override suspend fun saveGraphStampTypes(stampTypes: Set<String>) =
        write { putStringSet("graph_stamp_types", stampTypes) }

    override suspend fun saveLastSelectedNote(note: Note) = write {
        putString("last_note_id", note.id)
        putString("last_note_name", note.name)
        putString("last_note_owner_id", note.ownerId)
        putString("last_note_shared_id", note.sharedId)
    }
}
