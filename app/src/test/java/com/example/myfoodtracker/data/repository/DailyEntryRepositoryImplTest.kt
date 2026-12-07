package com.example.myfoodtracker.data.repository

import com.example.myfoodtracker.data.dao.DailyEntryDao
import com.example.myfoodtracker.data.entity.DailyEntryEntity
import com.example.myfoodtracker.data.entity.PeriodLogEntity
import com.example.myfoodtracker.domain.model.DailyEntry
import com.example.myfoodtracker.domain.model.FlowIntensity
import com.example.myfoodtracker.domain.model.PeriodLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test
    fun `hasAnyEntries delegates to dao`() {
        assertFalse(repository.hasAnyEntries())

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

        assertTrue(repository.hasAnyEntries())
    }

    @Test
    fun `saveDailyRecord maps entry and periodLog and delegates atomically`() {
        val date = LocalDate.of(2026, 11, 9)
        val entry = DailyEntry(
            date = date,
            mood = "pleasant",
            energyLevel = "high",
            sleepQuality = "well_rested",
            symptoms = listOf("cramps"),
            freeformNote = "Good morning",
            updatedAt = 5000L
        )
        val log = PeriodLog(date = date, flowIntensity = FlowIntensity.HEAVY, isConfirmed = true)

        repository.saveDailyRecord(date, entry, log)

        assertEquals(entry.mood, fakeDao.getByDate("2026-11-09")?.mood)
        assertEquals("HEAVY", fakeDao.periodLogsByDate["2026-11-09"]?.flowIntensity)

        repository.saveDailyRecord(date, null, null)

        assertNull(fakeDao.getByDate("2026-11-09"))
        assertNull(fakeDao.periodLogsByDate["2026-11-09"])
    }

    @Test
    fun `applyHistoricalImport keeps existing period log when overwrite is false`() {
        val date = LocalDate.of(2026, 11, 10)
        fakeDao.insertPeriodLog(
            PeriodLogEntity(date = "2026-11-10", flowIntensity = "LIGHT", isConfirmed = true)
        )

        repository.applyHistoricalImport(
            entriesToUpsert = listOf(
                DailyEntry(date = date, mood = "pleasant", freeformNote = "Imported", updatedAt = 100L)
            ),
            periodLogsToWrite = listOf(
                PeriodLog(date = date, flowIntensity = FlowIntensity.HEAVY, isConfirmed = true),
                PeriodLog(date = LocalDate.of(2026, 11, 11), flowIntensity = FlowIntensity.MEDIUM, isConfirmed = true)
            ),
            overwriteExistingPeriodLogs = false
        )

        assertEquals("Imported", fakeDao.getByDate("2026-11-10")?.freeformNote)
        assertEquals("LIGHT", fakeDao.periodLogsByDate["2026-11-10"]?.flowIntensity)
        assertEquals("MEDIUM", fakeDao.periodLogsByDate["2026-11-11"]?.flowIntensity)
    }

    @Test
    fun `applyHistoricalImport overwrites existing period log when overwrite is true`() {
        val date = LocalDate.of(2026, 11, 10)
        fakeDao.insertPeriodLog(
            PeriodLogEntity(date = "2026-11-10", flowIntensity = "LIGHT", isConfirmed = true)
        )

        repository.applyHistoricalImport(
            entriesToUpsert = emptyList(),
            periodLogsToWrite = listOf(
                PeriodLog(date = date, flowIntensity = FlowIntensity.HEAVY, isConfirmed = true),
                PeriodLog(date = LocalDate.of(2026, 11, 11), flowIntensity = FlowIntensity.SPOTTING, isConfirmed = true)
            ),
            overwriteExistingPeriodLogs = true
        )

        assertEquals("HEAVY", fakeDao.periodLogsByDate["2026-11-10"]?.flowIntensity)
        assertEquals("SPOTTING", fakeDao.periodLogsByDate["2026-11-11"]?.flowIntensity)
    }

    @Test
    fun `malformed dates in dao are safely ignored without crashing`() {
        fakeDao.seed(
            DailyEntryEntity(
                date = "not-a-date",
                mood = "neutral",
                energyLevel = null,
                sleepQuality = null,
                symptoms = emptyList(),
                freeformNote = null
            ),
            DailyEntryEntity(
                date = "2026-11-05",
                mood = "pleasant",
                energyLevel = null,
                sleepQuality = null,
                symptoms = emptyList(),
                freeformNote = null
            )
        )

        val rangeEntries = repository.getEntriesByDateRange(
            LocalDate.of(2026, 11, 1),
            LocalDate.of(2026, 11, 30)
        )
        assertEquals(1, rangeEntries.size)
        assertEquals(LocalDate.of(2026, 11, 5), rangeEntries.first().date)

        val malformedDao = object : FakeDailyEntryDao() {
            override fun getByDate(date: String): DailyEntryEntity =
                DailyEntryEntity(
                    date = "bad-date",
                    mood = "neutral",
                    energyLevel = null,
                    sleepQuality = null,
                    symptoms = emptyList(),
                    freeformNote = null
                )
        }
        assertNull(DailyEntryRepositoryImpl(malformedDao).getEntryByDate(LocalDate.of(2026, 11, 5)))
    }

    private open class FakeDailyEntryDao : DailyEntryDao {
        private val entriesByDate = linkedMapOf<String, DailyEntryEntity>()
        val periodLogsByDate = linkedMapOf<String, PeriodLogEntity>()
        private var nextPeriodId = 1L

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

        override fun hasAnyEntries(): Boolean = entriesByDate.isNotEmpty()

        override fun insertPeriodLog(log: PeriodLogEntity): Long {
            val assignedId = if (log.id == 0L) nextPeriodId++ else log.id
            periodLogsByDate[log.date] = log.copy(id = assignedId)
            return assignedId
        }

        override fun updatePeriodLogByDate(
            date: String,
            flowIntensity: String,
            isConfirmed: Boolean
        ): Int {
            val existing = periodLogsByDate[date] ?: return 0
            periodLogsByDate[date] = existing.copy(
                flowIntensity = flowIntensity,
                isConfirmed = isConfirmed
            )
            return 1
        }

        override fun deletePeriodLogByDate(date: String) {
            periodLogsByDate.remove(date)
        }

        override fun insertPeriodLogIgnore(log: PeriodLogEntity): Long {
            if (periodLogsByDate.containsKey(log.date)) return -1L
            return insertPeriodLog(log)
        }

        override fun applyHistoricalImport(
            entriesToUpsert: List<DailyEntryEntity>,
            periodLogsToWrite: List<PeriodLogEntity>,
            overwriteExistingPeriodLogs: Boolean
        ) {
            entriesToUpsert.forEach { upsert(it) }
            periodLogsToWrite.forEach { log ->
                if (overwriteExistingPeriodLogs) {
                    if (updatePeriodLogByDate(log.date, log.flowIntensity, log.isConfirmed) == 0) {
                        insertPeriodLog(log)
                    }
                } else {
                    insertPeriodLogIgnore(log)
                }
            }
        }
    }
}
