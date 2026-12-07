package com.example.myfoodtracker.data.dao

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import com.example.myfoodtracker.data.db.AppDatabase
import com.example.myfoodtracker.data.entity.DailyEntryEntity
import com.example.myfoodtracker.data.entity.PeriodLogEntity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DailyEntryDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dailyEntryDao: DailyEntryDao
    private lateinit var periodLogDao: PeriodLogDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dailyEntryDao = db.dailyEntryDao()
        periodLogDao = db.periodLogDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun saveDailyRecord_commitsEntryAndPeriodAtomicallyAndPreservesPeriodPkOnUpdate() {
        val date = "2026-11-03"
        assertFalse(dailyEntryDao.hasAnyEntries())
        assertFalse(periodLogDao.hasAnyLogs())

        val initialEntry = DailyEntryEntity(
            date = date,
            mood = "pleasant",
            energyLevel = "high",
            sleepQuality = "well_rested",
            symptoms = listOf("cramps", "bloating"),
            freeformNote = "Day 1 note",
            updatedAt = 1000L
        )
        val initialPeriod = PeriodLogEntity(
            date = date,
            flowIntensity = "MEDIUM",
            isConfirmed = true
        )

        dailyEntryDao.saveDailyRecord(date, initialEntry, initialPeriod)

        assertTrue(dailyEntryDao.hasAnyEntries())
        assertTrue(periodLogDao.hasAnyLogs())

        val storedPeriod1 = periodLogDao.getByDate(date)
        assertNotNull(storedPeriod1)
        val originalId = storedPeriod1!!.id
        assertEquals("MEDIUM", storedPeriod1.flowIntensity)

        // Update flow intensity and entry; verify PeriodLogEntity.id is preserved
        val updatedEntry = initialEntry.copy(mood = "neutral", updatedAt = 2000L)
        val updatedPeriod = PeriodLogEntity(
            id = 0L,
            date = date,
            flowIntensity = "HEAVY",
            isConfirmed = true
        )

        dailyEntryDao.saveDailyRecord(date, updatedEntry, updatedPeriod)

        val storedEntry = dailyEntryDao.getByDate(date)
        assertEquals("neutral", storedEntry?.mood)
        val storedPeriod2 = periodLogDao.getByDate(date)!!
        assertEquals(originalId, storedPeriod2.id)
        assertEquals("HEAVY", storedPeriod2.flowIntensity)

        // Clear both via null arguments
        dailyEntryDao.saveDailyRecord(date, null, null)

        assertNull(dailyEntryDao.getByDate(date))
        assertNull(periodLogDao.getByDate(date))
        assertFalse(dailyEntryDao.hasAnyEntries())
        assertFalse(periodLogDao.hasAnyLogs())
    }
}
