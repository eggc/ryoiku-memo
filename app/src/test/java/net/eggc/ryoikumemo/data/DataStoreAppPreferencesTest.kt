package net.eggc.ryoikumemo.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataStoreAppPreferencesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun TestScope.createPreferences() = DataStoreAppPreferences(
        PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.root.resolve("test.preferences_pb") }
    )

    @Test
    fun distinguishesUnsetGraphTypesFromEmpty() = runTest {
        val preferences = createPreferences()
        assertNull(preferences.graphStampTypes.first())

        preferences.saveGraphStampTypes(emptySet())

        assertEquals(emptySet<String>(), preferences.graphStampTypes.first())
    }

    @Test
    fun replacesSharedIdOfLastSelectedNote() = runTest {
        val preferences = createPreferences()
        val shared = Note("1", "相手のノート", "shared", "other")
        val own = Note("2", "自分のノート", null, "me")

        preferences.saveLastSelectedNote(shared)
        assertEquals(shared, preferences.lastSelectedNote.first())

        preferences.saveLastSelectedNote(own)
        assertEquals(own, preferences.lastSelectedNote.first())
    }
}
