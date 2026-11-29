package com.example.myfoodtracker.data.repository

import com.example.myfoodtracker.data.dao.PeriodLogDao
import com.example.myfoodtracker.data.entity.PeriodLogEntity
import com.example.myfoodtracker.domain.model.FlowIntensity
import com.example.myfoodtracker.domain.model.PeriodLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class PeriodRepositoryImplTest {

    private lateinit var fakeDao: FakePeriodLogDao
    private lateinit var repository: PeriodRepositoryImpl

    @Before
    fun setUp() {
        fakeDao = FakePeriodLogDao()
        repository = PeriodRepositoryImpl(fakeDao)
    }

    @Test
    fun `getLogsByDateRange maps entities to domain models`() {
        fakeDao.seed(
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
    fun `getAllLogs returns all mapped logs`() {
        fakeDao.seed(
            PeriodLogEntity(id = 3L, date = "2026-10-15", flowIntensity = "SPOTTING", isConfirmed = true)
        )

        val logs = repository.getAllLogs()

        assertEquals(1, logs.size)
        assertEquals(FlowIntensity.SPOTTING, logs.first().flowIntensity)
    }

    @Test
    fun `getLogByDate returns null when dao returns null`() {
        assertNull(repository.getLogByDate(LocalDate.of(2026, 11, 10)))
    }

    @Test
    fun `upsertLog maps domain model to entity and delegates to dao`() {
        val log = PeriodLog(
            id = 5L,
            date = LocalDate.of(2026, 11, 6),
            flowIntensity = FlowIntensity.LIGHT,
            isConfirmed = true
        )

        val result = repository.upsertLog(log)

        assertEquals(5L, result)
        assertEquals(
            PeriodLogEntity(
                id = 5L,
                date = "2026-11-06",
                flowIntensity = "LIGHT",
                isConfirmed = true
            ),
            fakeDao.getByDate("2026-11-06")
        )
    }

    @Test
    fun `deleteLogByDate delegates ISO date string to dao`() {
        fakeDao.seed(PeriodLogEntity(id = 1L, date = "2026-11-06", flowIntensity = "LIGHT"))

        repository.deleteLogByDate(LocalDate.of(2026, 11, 6))

        assertNull(fakeDao.getByDate("2026-11-06"))
    }

    private class FakePeriodLogDao : PeriodLogDao {
        private val logsByDate = linkedMapOf<String, PeriodLogEntity>()
        private var nextId = 1L

        fun seed(vararg entities: PeriodLogEntity) {
            entities.forEach { logsByDate[it.date] = it }
        }

        override fun upsert(log: PeriodLogEntity): Long {
            val assignedId = if (log.id == 0L) nextId++ else log.id
            logsByDate[log.date] = log.copy(id = assignedId)
            return assignedId
        }

        override fun getByDate(date: String): PeriodLogEntity? = logsByDate[date]

        override fun getAll(): List<PeriodLogEntity> =
            logsByDate.values.sortedBy { it.date }

        override fun getByDateRange(startDate: String, endDate: String): List<PeriodLogEntity> =
            logsByDate.values
                .filter { it.date >= startDate && it.date <= endDate }
                .sortedBy { it.date }

        override fun deleteByDate(date: String) {
            logsByDate.remove(date)
        }
    }
}
