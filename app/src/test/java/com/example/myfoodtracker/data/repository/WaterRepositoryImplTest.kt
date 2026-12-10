package com.example.myfoodtracker.data.repository

import com.example.myfoodtracker.data.db.WaterLogDao
import com.example.myfoodtracker.data.db.WaterLogEntity
import com.example.myfoodtracker.domain.model.DailyGoal
import com.example.myfoodtracker.domain.model.UserProfile
import com.example.myfoodtracker.domain.repository.SessionRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class WaterRepositoryImplTest {

    private lateinit var fakeWaterLogDao: FakeWaterLogDao
    private lateinit var fakeSessionRepository: FakeSessionRepository
    private lateinit var repository: WaterRepositoryImpl

    private val user1 = UserProfile(
        id = "user-1",
        username = "Alice",
        dailyGoal = DailyGoal()
    )

    private val user2 = UserProfile(
        id = "user-2",
        username = "Bob",
        dailyGoal = DailyGoal()
    )

    @Before
    fun setUp() {
        fakeWaterLogDao = FakeWaterLogDao()
        fakeSessionRepository = FakeSessionRepository()
        repository = WaterRepositoryImpl(fakeWaterLogDao, fakeSessionRepository)
    }

    @Test
    fun getAllWaterLogs_noActiveSession_returnsEmptyList() {
        fakeSessionRepository.clearSession()
        fakeWaterLogDao.insertWaterLog(
            WaterLogEntity(
                id = "w1",
                profileId = "user-1",
                date = "2026-10-31",
                amountMl = 250,
                loggedAt = 1000L
            )
        )
        val logs = repository.getAllWaterLogs()
        assertTrue(logs.isEmpty())
    }

    @Test
    fun getAllWaterLogs_withActiveSession_returnsOnlyActiveProfileLogs() {
        fakeSessionRepository.setActiveProfile(user1)
        fakeWaterLogDao.insertWaterLog(
            WaterLogEntity(
                id = "w1",
                profileId = "user-1",
                date = "2026-10-30",
                amountMl = 250,
                loggedAt = 1000L
            )
        )
        fakeWaterLogDao.insertWaterLog(
            WaterLogEntity(
                id = "w2",
                profileId = "user-2",
                date = "2026-10-30",
                amountMl = 500,
                loggedAt = 1100L
            )
        )
        fakeWaterLogDao.insertWaterLog(
            WaterLogEntity(
                id = "w3",
                profileId = "user-1",
                date = "2026-10-31",
                amountMl = 300,
                loggedAt = 1200L
            )
        )

        val logs = repository.getAllWaterLogs()
        assertEquals(2, logs.size)
        assertEquals("w1", logs[0].id)
        assertEquals("2026-10-30", logs[0].date)
        assertEquals(1000L, logs[0].loggedAt)
        assertEquals(250, logs[0].amountMl)
        assertEquals("user-1", logs[0].profileId)
        assertEquals("w3", logs[1].id)
        assertEquals(300, logs[1].amountMl)
        assertEquals("user-1", logs[1].profileId)
    }

    @Test
    fun logWater_insertsAndReturnsTotal() {
        fakeSessionRepository.setActiveProfile(user1)
        val total1 = repository.logWater(250, "2026-10-31")
        assertEquals(250, total1)

        val total2 = repository.logWater(300, "2026-10-31")
        assertEquals(550, total2)

        val totalDifferentDate = repository.logWater(400, "2026-11-01")
        assertEquals(400, totalDifferentDate)

        assertEquals(550, repository.getWaterTotalMl("2026-10-31"))
    }

    @Test
    fun getWaterLogsByDateRange_delegatesToTargetedDaoQueryAndScopesProfile() {
        fakeSessionRepository.clearSession()
        assertTrue(repository.getWaterLogsByDateRange("2026-10-01", "2026-10-31").isEmpty())
        assertEquals(0, fakeWaterLogDao.getByDateRangeCalls)

        fakeSessionRepository.setActiveProfile(user1)
        fakeWaterLogDao.insertWaterLog(
            WaterLogEntity("w1", "user-1", "2026-10-01", 250, 1000L)
        )
        fakeWaterLogDao.insertWaterLog(
            WaterLogEntity("w2", "user-1", "2026-10-15", 300, 1100L)
        )
        fakeWaterLogDao.insertWaterLog(
            WaterLogEntity("w3", "user-2", "2026-10-15", 500, 1200L)
        )

        val logs = repository.getWaterLogsByDateRange("2026-10-10", "2026-10-20")

        assertEquals(1, fakeWaterLogDao.getByDateRangeCalls)
        assertEquals(1, logs.size)
        assertEquals("w2", logs[0].id)
    }

    private class FakeWaterLogDao : WaterLogDao {
        val logs = mutableListOf<WaterLogEntity>()
        var getByDateRangeCalls = 0

        override fun getTotalWaterMlByProfileIdAndDate(profileId: String, date: String): Int {
            return logs.filter { it.profileId == profileId && it.date == date }.sumOf { it.amountMl }
        }

        override fun getWaterLogsByProfileId(profileId: String): List<WaterLogEntity> {
            return logs.filter { it.profileId == profileId }
        }

        override fun getWaterLogsByProfileIdAndDateRange(
            profileId: String,
            fromDate: String,
            toDate: String
        ): List<WaterLogEntity> {
            getByDateRangeCalls++
            return logs.filter {
                it.profileId == profileId && it.date >= fromDate && it.date <= toDate
            }
        }

        override fun insertWaterLog(waterLog: WaterLogEntity) {
            logs.add(waterLog)
        }
    }

    private class FakeSessionRepository : SessionRepository {
        private var activeProfile: UserProfile? = null

        override fun getActiveProfile(): UserProfile? = activeProfile
        override fun setActiveProfile(profile: UserProfile, rememberDevice: Boolean) { activeProfile = profile }
        override fun getActiveProfileId(): String? = activeProfile?.id
        override fun clearSession() { activeProfile = null }
        override fun getRememberedProfileId(): String? = null
    }
}
