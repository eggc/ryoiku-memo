package net.eggc.ryoikumemo.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.eggc.ryoikumemo.rule.FirestoreEmulatorRule
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class FirestoreRoomClimateRepositoryTest {
    @get:Rule
    val emulatorRule = FirestoreEmulatorRule()

    private lateinit var repository: FirestoreRoomClimateRepository
    private lateinit var ownerId: String
    private lateinit var noteId: String

    private val first = RoomReading(LocalTime.of(0, 5), 27.6, 50.0, 16.2, 1.85, 13.3)
    private val second = RoomReading(LocalTime.of(23, 5), 27.5, 49.0)

    @Before
    fun setUp() = runBlocking {
        repository = FirestoreRoomClimateRepository(emulatorRule.db)
        val note = FirestoreNoteRepository(emulatorRule.db, emulatorRule.auth).createNote("Room Test")
        ownerId = note.ownerId
        noteId = note.id
    }

    private suspend fun june() = repository.getMonthFlow(ownerId, noteId, LocalDate.of(2023, 6, 15)).first()

    @Test
    fun getMonthFlow_returnsOnlyDaysOfMonth() = runBlocking {
        val days = listOf("2023-05-31", "2023-06-01", "2023-06-30", "2023-07-01")
            .map { RoomClimateDay(LocalDate.parse(it), listOf(first, second)) }

        repository.save(ownerId, noteId, days)

        assertEquals(days.subList(1, 3), june())
    }

    @Test
    fun save_mergesReadingsOfSameDay() = runBlocking {
        val date = LocalDate.of(2023, 6, 1)
        repository.save(ownerId, noteId, listOf(RoomClimateDay(date, listOf(second))))

        repository.save(ownerId, noteId, listOf(RoomClimateDay(date, listOf(first))))

        assertEquals(listOf(RoomClimateDay(date, listOf(first, second))), june())
    }
}
