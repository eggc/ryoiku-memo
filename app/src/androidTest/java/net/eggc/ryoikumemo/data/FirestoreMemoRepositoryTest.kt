package net.eggc.ryoikumemo.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import net.eggc.ryoikumemo.rule.FirestoreEmulatorRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FirestoreMemoRepositoryTest {

    @get:Rule
    val emulatorRule = FirestoreEmulatorRule()

    @Test
    fun memoLifecycle() = runBlocking<Unit> {
        val repository = FirestoreMemoRepository(emulatorRule.db)
        val ownerId = emulatorRule.auth.currentUser!!.uid
        val noteId = FirestoreNoteRepository(emulatorRule.db, emulatorRule.auth).createNote("Memo Test").id

        suspend fun awaitMemos(vararg expected: String) = withTimeout(10_000) {
            repository.getMemosFlow(ownerId, noteId)
                .first { memos -> memos.map { "${it.title}:${it.body}" } == expected.toList() }
        }

        val id = repository.saveMemo(ownerId, noteId, null, "food", "rice")
        awaitMemos("food:rice")

        repository.saveMemo(ownerId, noteId, id, "food", "bread")
        awaitMemos("food:bread")

        repository.deleteMemo(ownerId, noteId, id)
        awaitMemos()
    }
}
