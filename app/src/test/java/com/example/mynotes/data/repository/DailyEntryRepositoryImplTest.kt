package com.example.mynotes.data.repository

import com.example.mynotes.data.dao.DailyEntryDao
import com.example.mynotes.data.dao.PeriodLogDao
import com.example.mynotes.data.entity.DailyEntryEntity
import com.example.mynotes.data.entity.PeriodLogEntity
import com.example.mynotes.domain.model.DailyEntry
import com.example.mynotes.domain.model.DailyRecord
import com.example.mynotes.domain.model.FlowIntensity
import com.example.mynotes.domain.model.PeriodLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class DailyEntryRepositoryImplTest {

    private lateinit var fakeDao: FakeDailyEntryDao
    private lateinit var fakePeriodLogDao: FakePeriodLogDao
    private lateinit var repository: DailyEntryRepositoryImpl

    @Before
    fun setUp() {
        fakeDao = FakeDailyEntryDao()
        fakePeriodLogDao = FakePeriodLogDao()
        repository = DailyEntryRepositoryImpl(fakeDao, fakePeriodLogDao)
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
        assertNull(
            DailyEntryRepositoryImpl(malformedDao, fakePeriodLogDao)
                .getEntryByDate(LocalDate.of(2026, 11, 5))
        )
    }

    @Test
    fun `getLogsByDateRange maps entities to domain models`() {
        fakePeriodLogDao.seed(
            PeriodLogEntity(id = 1L, date = "2026-11-03", flowIntensity = "MEDIUM", isConfirmed = true),
            PeriodLogEntity(id = 2L, date = "2026-11-04", flowIntensity = "heavy", isConfirmed = true),
            PeriodLogEntity(id = 3L, date = "2026-12-01", flowIntensity = "LIGHT", isConfirmed = true)
        )

        val logs = repository.getLogsByDateRange(
            LocalDate.of(2026, 11, 1),
            LocalDate.of(2026, 11, 30)
        )

        assertEquals(2, logs.size)
        assertEquals(PeriodLog(1L, LocalDate.of(2026, 11, 3), FlowIntensity.MEDIUM, true), logs[0])
        assertEquals(PeriodLog(2L, LocalDate.of(2026, 11, 4), FlowIntensity.HEAVY, true), logs[1])
    }

    @Test
    fun `getAllLogs returns all mapped logs and defaults unknown flowIntensity to MEDIUM`() {
        fakePeriodLogDao.seed(
            PeriodLogEntity(id = 3L, date = "2026-10-15", flowIntensity = "SPOTTING", isConfirmed = true),
            PeriodLogEntity(id = 4L, date = "2026-10-16", flowIntensity = "UNKNOWN_FLOW", isConfirmed = false)
        )

        val logs = repository.getAllLogs()

        assertEquals(2, logs.size)
        assertEquals(FlowIntensity.SPOTTING, logs[0].flowIntensity)
        assertEquals(FlowIntensity.MEDIUM, logs[1].flowIntensity)
        assertFalse(logs[1].isConfirmed)
    }

    @Test
    fun `getLogByDate returns null when dao returns null or date is malformed`() {
        assertNull(repository.getLogByDate(LocalDate.of(2026, 11, 10)))

        val malformedPeriodDao = object : FakePeriodLogDao() {
            override fun getByDate(date: String): PeriodLogEntity =
                PeriodLogEntity(id = 9L, date = "bad-date", flowIntensity = "MEDIUM")
        }
        assertNull(
            DailyEntryRepositoryImpl(fakeDao, malformedPeriodDao)
                .getLogByDate(LocalDate.of(2026, 11, 10))
        )
    }

    @Test
    fun `hasAnyLogs delegates to periodLogDao`() {
        assertFalse(repository.hasAnyLogs())

        fakePeriodLogDao.seed(PeriodLogEntity(id = 1L, date = "2026-11-06", flowIntensity = "LIGHT"))

        assertTrue(repository.hasAnyLogs())
    }

    @Test
    fun `malformed period log dates in dao are safely ignored`() {
        fakePeriodLogDao.seed(
            PeriodLogEntity(id = 1L, date = "bad-date", flowIntensity = "MEDIUM"),
            PeriodLogEntity(id = 2L, date = "2026-11-06", flowIntensity = "LIGHT")
        )

        assertEquals(1, repository.getAllLogs().size)
        assertEquals(
            1,
            repository.getLogsByDateRange(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)).size
        )
    }

    @Test
    fun `getDailyRecord composes entry and periodLog across all four presence combinations`() {
        val neitherDate = LocalDate.of(2026, 11, 1)
        val entryOnlyDate = LocalDate.of(2026, 11, 2)
        val logOnlyDate = LocalDate.of(2026, 11, 3)
        val bothDate = LocalDate.of(2026, 11, 4)

        fakeDao.seed(
            DailyEntryEntity(
                date = "2026-11-02",
                mood = "pleasant",
                energyLevel = null,
                sleepQuality = null,
                symptoms = emptyList(),
                freeformNote = "Entry only",
                updatedAt = 10L
            ),
            DailyEntryEntity(
                date = "2026-11-04",
                mood = "neutral",
                energyLevel = null,
                sleepQuality = null,
                symptoms = emptyList(),
                freeformNote = "Both",
                updatedAt = 20L
            )
        )
        fakePeriodLogDao.seed(
            PeriodLogEntity(id = 1L, date = "2026-11-03", flowIntensity = "LIGHT", isConfirmed = true),
            PeriodLogEntity(id = 2L, date = "2026-11-04", flowIntensity = "HEAVY", isConfirmed = true)
        )

        assertEquals(DailyRecord(neitherDate, null, null), repository.getDailyRecord(neitherDate))

        val entryOnly = repository.getDailyRecord(entryOnlyDate)
        assertEquals(entryOnlyDate, entryOnly.date)
        assertEquals("Entry only", entryOnly.dailyEntry?.freeformNote)
        assertNull(entryOnly.periodLog)

        val logOnly = repository.getDailyRecord(logOnlyDate)
        assertEquals(logOnlyDate, logOnly.date)
        assertNull(logOnly.dailyEntry)
        assertEquals(FlowIntensity.LIGHT, logOnly.periodLog?.flowIntensity)

        val both = repository.getDailyRecord(bothDate)
        assertEquals(bothDate, both.date)
        assertEquals("Both", both.dailyEntry?.freeformNote)
        assertEquals(FlowIntensity.HEAVY, both.periodLog?.flowIntensity)
    }

    @Test
    fun `hasAnyHistory returns true iff entries or period logs exist`() {
        assertFalse(repository.hasAnyHistory())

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
        assertTrue(repository.hasAnyHistory())

        fakeDao.deleteByDate("2026-11-08")
        assertFalse(repository.hasAnyHistory())

        fakePeriodLogDao.seed(PeriodLogEntity(id = 1L, date = "2026-11-09", flowIntensity = "MEDIUM"))
        assertTrue(repository.hasAnyHistory())

        fakeDao.seed(
            DailyEntryEntity(
                date = "2026-11-09",
                mood = "pleasant",
                energyLevel = null,
                sleepQuality = null,
                symptoms = emptyList(),
                freeformNote = null
            )
        )
        assertTrue(repository.hasAnyHistory())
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

    private open class FakePeriodLogDao : PeriodLogDao {
        private val logsByDate = linkedMapOf<String, PeriodLogEntity>()

        fun seed(vararg entities: PeriodLogEntity) {
            entities.forEach { logsByDate[it.date] = it }
        }

        override fun getByDate(date: String): PeriodLogEntity? = logsByDate[date]

        override fun getAll(): List<PeriodLogEntity> =
            logsByDate.values.sortedBy { it.date }

        override fun getByDateRange(startDate: String, endDate: String): List<PeriodLogEntity> =
            logsByDate.values
                .filter { it.date >= startDate && it.date <= endDate }
                .sortedBy { it.date }

        override fun hasAnyLogs(): Boolean = logsByDate.isNotEmpty()
    }
}
