package com.example.myfoodtracker.data.repository

import com.example.myfoodtracker.data.dao.DailyEntryDao
import com.example.myfoodtracker.data.entity.DailyEntryEntity
import com.example.myfoodtracker.domain.model.DailyEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class DailyEntryRepositoryImplTest {

    private lateinit var fakeDao: FakeDailyEntryDao
    private lateinit var repository: DailyEntryRepositoryImpl

    @Before
    fun setUp() {
        fakeDao = FakeDailyEntryDao()
        repository = DailyEntryRepositoryImpl(fakeDao)
    }

    @Test
    fun `getEntriesByDateRange maps entities to domain models`() {
        fakeDao.seed(
            DailyEntryEntity(
                date = "2026-11-03",
                mood = "pleasant",
                energyLevel = "high",
                sleepQuality = "well_rested",
                symptoms = listOf("cramps", "headache"),
                freeformNote = "Felt good",
                updatedAt = 12345L
            ),
            DailyEntryEntity(
                date = "2026-12-01",
                mood = "neutral",
                energyLevel = null,
                sleepQuality = null,
                symptoms = emptyList(),
                freeformNote = null,
                updatedAt = 23456L
            )
        )

        val entries = repository.getEntriesByDateRange(
            LocalDate.of(2026, 11, 1),
            LocalDate.of(2026, 11, 30)
        )

        assertEquals(1, entries.size)
        assertEquals(
            DailyEntry(
                date = LocalDate.of(2026, 11, 3),
                mood = "pleasant",
                energyLevel = "high",
                sleepQuality = "well_rested",
                symptoms = listOf("cramps", "headache"),
                freeformNote = "Felt good",
                updatedAt = 12345L
            ),
            entries.first()
        )
    }

    @Test
    fun `getEntryByDate returns null when dao returns null`() {
        assertNull(repository.getEntryByDate(LocalDate.of(2026, 11, 5)))
    }

    @Test
    fun `upsertEntry maps domain model to entity and delegates to dao`() {
        val entry = DailyEntry(
            date = LocalDate.of(2026, 11, 8),
            mood = "neutral",
            energyLevel = null,
            sleepQuality = "average",
            symptoms = emptyList(),
            freeformNote = "Quiet day",
            updatedAt = 999L
        )

        repository.upsertEntry(entry)

        assertEquals(
            DailyEntryEntity(
                date = "2026-11-08",
                mood = "neutral",
                energyLevel = null,
                sleepQuality = "average",
                symptoms = emptyList(),
                freeformNote = "Quiet day",
                updatedAt = 999L
            ),
            fakeDao.getByDate("2026-11-08")
        )
    }

    @Test
    fun `deleteEntryByDate delegates ISO date string to dao`() {
        fakeDao.seed(
            DailyEntryEntity(
                date = "2026-11-08",
                mood = "neutral",
                energyLevel = null,
                sleepQuality = null,
                symptoms = emptyList(),
                freeformNote = null
            )
        )

        repository.deleteEntryByDate(LocalDate.of(2026, 11, 8))

        assertNull(fakeDao.getByDate("2026-11-08"))
    }

    private class FakeDailyEntryDao : DailyEntryDao {
        private val entriesByDate = linkedMapOf<String, DailyEntryEntity>()

        fun seed(vararg entities: DailyEntryEntity) {
            entities.forEach { entriesByDate[it.date] = it }
        }

        override fun upsert(entry: DailyEntryEntity) {
            entriesByDate[entry.date] = entry
        }

        override fun getByDate(date: String): DailyEntryEntity? = entriesByDate[date]

        override fun getByDateRange(startDate: String, endDate: String): List<DailyEntryEntity> =
            entriesByDate.values
                .filter { it.date >= startDate && it.date <= endDate }
                .sortedBy { it.date }

        override fun deleteByDate(date: String) {
            entriesByDate.remove(date)
        }
    }
}
