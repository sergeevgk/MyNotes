package com.example.mynotes.data.repository

import com.example.mynotes.data.db.FoodEntity
import com.example.mynotes.data.db.FoodFrequencyRow
import com.example.mynotes.data.db.MealDao
import com.example.mynotes.data.db.MealEntryEntity
import com.example.mynotes.data.db.MealWithFoods
import com.example.mynotes.domain.model.DailyGoal
import com.example.mynotes.domain.model.FoodEntryInput
import com.example.mynotes.domain.model.UserProfile
import com.example.mynotes.domain.repository.SessionRepository
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.util.concurrent.atomic.AtomicReference

class MealRepositoryImplTest {

    private lateinit var fakeMealDao: FakeMealDao
    private lateinit var fakeSessionRepository: FakeSessionRepository
    private lateinit var repository: MealRepositoryImpl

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
        fakeMealDao = FakeMealDao()
        fakeSessionRepository = FakeSessionRepository()
        repository = MealRepositoryImpl(fakeMealDao, fakeSessionRepository)
    }

    @Test
    fun getMealEntries_noActiveSession_returnsEmptyList() {
        fakeSessionRepository.clearSession()
        val entries = repository.getMealEntries()
        assertTrue(entries.isEmpty())
    }

    @Test
    fun profileIsolation_differentUsersSeeOnlyTheirOwnMeals() {
        // User 1 adds 2 meals
        fakeSessionRepository.setActiveProfile(user1)
        repository.logQuickAdd("Item 1", 100.0, 10.0, 10.0, 5.0, "LUNCH", "2026-09-30")
        repository.logQuickAdd("Item 2", 200.0, 15.0, 20.0, 8.0, "DINNER", "2026-09-30")
        assertEquals(2, repository.getMealEntries().size)

        // Switch to User 2: has 0 meals
        fakeSessionRepository.setActiveProfile(user2)
        assertEquals(0, repository.getMealEntries().size)

        // User 2 adds 1 meal
        repository.logQuickAdd("Item 3", 150.0, 12.0, 15.0, 4.0, "SNACK", "2026-09-30")
        assertEquals(1, repository.getMealEntries().size)

        // Total meals in DB is 3, but user 1 still sees only 2 and user 2 sees only 1
        assertEquals(3, fakeMealDao.meals.size)
        fakeSessionRepository.setActiveProfile(user1)
        assertEquals(2, repository.getMealEntries().size)
    }

    @Test
    fun deleteMealEntry_onlyDeletesMealIfProfileMatches() {
        fakeSessionRepository.setActiveProfile(user1)
        repository.logQuickAdd("Item 1", 100.0, 10.0, 10.0, 5.0, "LUNCH", "2026-09-30")
        val user1Meal = repository.getMealEntries().first()

        // User 2 attempts to delete User 1's meal
        fakeSessionRepository.setActiveProfile(user2)
        repository.deleteMealEntry(user1Meal.id)

        // Switch back to User 1: meal was not deleted
        fakeSessionRepository.setActiveProfile(user1)
        assertEquals(1, repository.getMealEntries().size)

        // User 1 deletes their own meal
        repository.deleteMealEntry(user1Meal.id)
        assertEquals(0, repository.getMealEntries().size)
    }

    @Test
    fun getMealEntriesByDate_noActiveSession_returnsEmptyList() {
        fakeSessionRepository.clearSession()
        val entries = repository.getMealEntriesByDate("2026-09-30")
        assertTrue(entries.isEmpty())
    }

    @Test
    fun getMealEntriesByDate_filtersByProfileIdAndDate() {
        fakeSessionRepository.setActiveProfile(user1)
        val today = "2026-09-30"
        val yesterday = "2026-09-29"

        fakeMealDao.insertMeal(
            MealEntryEntity(
                id = "meal-1",
                profileId = "user-1",
                title = "User 1 Today Meal",
                date = today,
                time = "08:00"
            )
        )
        fakeMealDao.insertMeal(
            MealEntryEntity(
                id = "meal-2",
                profileId = "user-1",
                title = "User 1 Yesterday Meal",
                date = yesterday,
                time = "12:00"
            )
        )
        fakeMealDao.insertMeal(
            MealEntryEntity(
                id = "meal-3",
                profileId = "user-2",
                title = "User 2 Today Meal",
                date = today,
                time = "18:00"
            )
        )

        val todayEntries = repository.getMealEntriesByDate(today)
        assertEquals(1, todayEntries.size)
        assertEquals("meal-1", todayEntries[0].id)
        assertEquals("User 1 Today Meal", todayEntries[0].title)

        val yesterdayEntries = repository.getMealEntriesByDate(yesterday)
        assertEquals(1, yesterdayEntries.size)
        assertEquals("meal-2", yesterdayEntries[0].id)

        val emptyDateEntries = repository.getMealEntriesByDate("2026-10-01")
        assertTrue(emptyDateEntries.isEmpty())
    }

    @Test
    fun logQuickAdd_withActiveSession_createsMealWithSlotTitleAndFood() {
        fakeSessionRepository.setActiveProfile(user1)

        repository.logQuickAdd("Office lunch", 500.0, 20.0, 45.0, 15.0, "LUNCH", "2026-09-30")

        assertEquals(0, fakeMealDao.readQueryCalls)
        assertEquals(1, fakeMealDao.meals.size)
        assertEquals(1, fakeMealDao.foods.size)
        assertEquals("LUNCH", fakeMealDao.meals[0].title)
        assertEquals("2026-09-30", fakeMealDao.meals[0].date)
        assertEquals("user-1", fakeMealDao.meals[0].profileId)
        assertEquals("Office lunch", fakeMealDao.foods[0].name)
        assertEquals(500.0, fakeMealDao.foods[0].calories, 0.001)
        assertEquals(20.0, fakeMealDao.foods[0].protein, 0.001)
        assertEquals(45.0, fakeMealDao.foods[0].carbs, 0.001)
        assertEquals(15.0, fakeMealDao.foods[0].fat, 0.001)
        val entries = repository.getMealEntriesByDate("2026-09-30")
        assertEquals(1, entries.size)
        assertEquals("LUNCH", entries[0].title)
    }

    @Test
    fun logQuickAdd_historicalDate_landsOnTargetDate() {
        fakeSessionRepository.setActiveProfile(user1)

        // This test already exists pattern-wise as logQuickAdd_historicalDate_writesToGivenDateNotToday;
        // asserted here explicitly against the near-midnight target date contract: the persisted
        // entity must carry the target date, never LocalDate.now().toString().
        repository.logQuickAdd("Late snack", 220.0, 8.0, 20.0, 6.0, "SNACK", "2026-01-01")

        assertEquals("2026-01-01", fakeMealDao.meals[0].date)
        assertEquals("2026-01-01", repository.getMealEntriesByDate("2026-01-01").first().date)
    }

    @Test
    fun logQuickAdd_noActiveSession_writesNothing() {
        fakeSessionRepository.clearSession()

        repository.logQuickAdd("Snack", 100.0, 1.0, 1.0, 1.0, "SNACK", "2026-09-30")

        assertEquals(0, fakeMealDao.readQueryCalls)
        assertTrue(fakeMealDao.meals.isEmpty())
        assertTrue(fakeMealDao.foods.isEmpty())
    }

    @Test
    fun logQuickAdd_dateIsolation_eachDateHasOwnEntries() {        fakeSessionRepository.setActiveProfile(user1)
        repository.logQuickAdd("Lunch", 500.0, 20.0, 45.0, 15.0, "LUNCH", "2026-09-30")
        repository.logQuickAdd("Snack", 100.0, 1.0, 10.0, 5.0, "SNACK", "2026-09-29")

        assertEquals(1, repository.getMealEntriesByDate("2026-09-30").size)
        assertEquals(1, repository.getMealEntriesByDate("2026-09-29").size)
        assertEquals("LUNCH", repository.getMealEntriesByDate("2026-09-30")[0].title)
        assertEquals("SNACK", repository.getMealEntriesByDate("2026-09-29")[0].title)
    }

    @Test
    fun deleteMealEntry_removesParentAndCascadedFoods() {
        fakeSessionRepository.setActiveProfile(user1)
        repository.logQuickAdd("Lunch", 500.0, 20.0, 45.0, 15.0, "LUNCH", "2026-09-30")
        val mealId = fakeMealDao.meals[0].id
        assertEquals(1, fakeMealDao.foods.size)

        repository.deleteMealEntry(mealId)

        assertTrue(fakeMealDao.meals.isEmpty())
        assertTrue(fakeMealDao.foods.none { it.mealId == mealId })
        assertTrue(repository.getMealEntriesByDate("2026-09-30").isEmpty())
    }

    @Test
    fun restoreMealEntry_reinsertsSameIdAndFoods() {
        fakeSessionRepository.setActiveProfile(user1)
        repository.logQuickAdd("Office lunch", 500.0, 20.0, 45.0, 15.0, "LUNCH", "2026-09-30")
        val deleted = repository.getMealEntriesByDate("2026-09-30").first()
        repository.deleteMealEntry(deleted.id)
        assertTrue(repository.getMealEntriesByDate("2026-09-30").isEmpty())
        val readsBefore = fakeMealDao.readQueryCalls

        repository.restoreMealEntry(deleted)

        assertEquals(readsBefore, fakeMealDao.readQueryCalls)
        val restored = repository.getMealEntriesByDate("2026-09-30")
        assertEquals(1, restored.size)
        assertEquals(deleted.id, restored[0].id)
        assertEquals("LUNCH", restored[0].title)
        assertEquals("2026-09-30", restored[0].date)
        assertEquals(1, restored[0].foods.size)
        assertEquals("Office lunch", restored[0].foods[0].name)
        assertEquals(500.0, restored[0].foods[0].calories, 0.001)
        assertEquals(1, fakeMealDao.meals.size)
        assertEquals(1, fakeMealDao.foods.size)
    }

    @Test
    fun restoreMealEntry_noActiveSession_writesNothing() {
        fakeSessionRepository.setActiveProfile(user1)
        repository.logQuickAdd("Lunch", 500.0, 20.0, 45.0, 15.0, "LUNCH", "2026-09-30")
        val deleted = repository.getMealEntriesByDate("2026-09-30").first()
        val readsBefore = fakeMealDao.readQueryCalls

        fakeSessionRepository.clearSession()
        repository.restoreMealEntry(deleted)

        assertEquals(readsBefore, fakeMealDao.readQueryCalls)
        // Pre-existing quick-add row untouched; restore added nothing.
        assertEquals(1, fakeMealDao.meals.size)
        assertEquals(1, fakeMealDao.foods.size)
    }

    @Test
    fun logQuickAdd_writesThroughTransactionalCompositeMethod() {
        fakeSessionRepository.setActiveProfile(user1)

        repository.logQuickAdd("Lunch", 500.0, 20.0, 45.0, 15.0, "LUNCH", "2026-09-30")

        // The meal+food pair must go through the atomic @Transaction DAO method,
        // not two separate primitive inserts.
        assertEquals(1, fakeMealDao.transactionalInsertCalls)
        assertEquals(0, fakeMealDao.directInsertMealCalls)
    }

    @Test
    fun logFoodEntry_writesThroughTransactionalCompositeMethod() {
        fakeSessionRepository.setActiveProfile(user1)

        repository.logFoodEntry(
            "Rice", 200.0, 260.0, 5.0, 56.0, 0.6, 1.0, "DINNER", "2026-09-30"
        )

        assertEquals(1, fakeMealDao.transactionalInsertCalls)
        assertEquals(0, fakeMealDao.directInsertMealCalls)
    }

    @Test
    fun deleteMealEntry_dateIsolation_otherDatesUntouched() {
        fakeSessionRepository.setActiveProfile(user1)
        repository.logQuickAdd("Lunch", 500.0, 20.0, 45.0, 15.0, "LUNCH", "2026-09-30")
        repository.logQuickAdd("Snack", 100.0, 1.0, 10.0, 5.0, "SNACK", "2026-09-29")
        val todayId = repository.getMealEntriesByDate("2026-09-30").first().id
        val readsBefore = fakeMealDao.readQueryCalls

        repository.deleteMealEntry(todayId)

        assertEquals(readsBefore, fakeMealDao.readQueryCalls)
        assertTrue(repository.getMealEntriesByDate("2026-09-30").isEmpty())
        assertEquals(1, repository.getMealEntriesByDate("2026-09-29").size)
    }

    @Test
    fun logFoodEntries_insertsAllInSingleBatchTransactionWithZeroReads() {
        fakeSessionRepository.setActiveProfile(user1)
        val entries = listOf(
            FoodEntryInput("Chicken", 150.0, 240.0, 45.0, 0.0, 5.0, 0.0),
            FoodEntryInput("Rice", 200.0, 260.0, 5.0, 56.0, 0.6, 1.0)
        )

        repository.logFoodEntries(entries, "lunch", "2026-09-30")

        assertEquals(1, fakeMealDao.batchTransactionalInsertCalls)
        assertEquals(0, fakeMealDao.transactionalInsertCalls)
        assertEquals(0, fakeMealDao.readQueryCalls)
        assertEquals(2, fakeMealDao.meals.size)
        assertEquals(2, fakeMealDao.foods.size)
        assertTrue(fakeMealDao.meals.all { it.title == "LUNCH" && it.date == "2026-09-30" })
    }

    @Test
    fun getFoodFrequencies_delegatesToDaoAndHandlesNullSession() {
        fakeSessionRepository.clearSession()
        assertTrue(repository.getFoodFrequencies().isEmpty())

        fakeSessionRepository.setActiveProfile(user1)
        repository.logFoodEntry("Oats", 80.0, 300.0, 10.0, 54.0, 5.0, 8.0, "BREAKFAST", "2026-09-30")
        repository.logFoodEntry(" oats ", 80.0, 300.0, 10.0, 54.0, 5.0, 8.0, "BREAKFAST", "2026-09-29")

        val frequencies = repository.getFoodFrequencies()
        assertEquals(mapOf("oats" to 2), frequencies)
        assertEquals(1, fakeMealDao.frequencyQueryCalls)
    }

    @Test
    fun getMealEntriesByDateRange_delegatesToTargetedDaoQuery() {
        fakeSessionRepository.setActiveProfile(user1)
        repository.logQuickAdd("Early", 100.0, 10.0, 10.0, 5.0, "BREAKFAST", "2026-09-01")
        repository.logQuickAdd("Inside", 200.0, 20.0, 20.0, 5.0, "LUNCH", "2026-09-15")
        repository.logQuickAdd("Late", 300.0, 30.0, 30.0, 5.0, "DINNER", "2026-09-30")

        val ranged = repository.getMealEntriesByDateRange("2026-09-10", "2026-09-20")

        assertEquals(1, fakeMealDao.dateRangeQueryCalls)
        assertEquals(1, ranged.size)
        assertEquals("2026-09-15", ranged[0].date)
    }

    @Test
    fun getRecentFoods_noActiveSession_returnsEmptyListWithoutQueryingDao() {
        fakeSessionRepository.clearSession()

        val recent = repository.getRecentFoods(10)

        assertTrue(recent.isEmpty())
        assertEquals(0, fakeMealDao.recentFoodsQueryCalls)
    }

    @Test
    fun getRecentFoods_delegatesToDaoWithClampedLimitAndMapsToDomain() {
        fakeSessionRepository.setActiveProfile(user1)
        fakeMealDao.insertMealWithFoods(
            MealEntryEntity(
                id = "m1",
                profileId = "user-1",
                title = "BREAKFAST",
                date = "2026-10-01",
                time = "08:00"
            ),
            listOf(
                FoodEntity(
                    id = 1,
                    mealId = "m1",
                    name = "Oats",
                    weight = 50.0,
                    calories = 190.0,
                    carbs = 34.0,
                    fat = 3.0,
                    protein = 6.0,
                    fiber = 4.0
                )
            )
        )
        fakeMealDao.insertMealWithFoods(
            MealEntryEntity(
                id = "m2",
                profileId = "user-1",
                title = "LUNCH",
                date = "2026-10-02",
                time = "12:00"
            ),
            listOf(
                FoodEntity(
                    id = 2,
                    mealId = "m2",
                    name = "Chicken",
                    weight = 200.0,
                    calories = 300.0,
                    carbs = 0.0,
                    fat = 6.0,
                    protein = 60.0,
                    fiber = 0.0
                )
            )
        )

        val recent = repository.getRecentFoods(limit = 50)
        assertEquals(1, fakeMealDao.recentFoodsQueryCalls)
        assertEquals(10, fakeMealDao.lastRecentFoodsLimit)
        assertEquals(2, recent.size)
        assertEquals("Chicken", recent[0].name)
        assertEquals(200.0, recent[0].weight, 0.001)
        assertEquals("Oats", recent[1].name)

        val clampedLow = repository.getRecentFoods(limit = 0)
        assertEquals(1, fakeMealDao.lastRecentFoodsLimit)
        assertEquals(1, clampedLow.size)
        assertEquals("Chicken", clampedLow[0].name)
    }

    private class FakeSessionRepository : SessionRepository {
        private val current = AtomicReference<UserProfile?>(null)
        private var rememberedId: String? = null

        override fun getActiveProfile(): UserProfile? = current.get()
        override fun getActiveProfileId(): String? = current.get()?.id
        override fun setActiveProfile(profile: UserProfile, rememberDevice: Boolean) {
            current.set(profile)
            rememberedId = if (rememberDevice) profile.id else null
        }
        override fun getRememberedProfileId(): String? = rememberedId
        override fun clearSession() {
            current.set(null)
            rememberedId = null
        }
    }

    private class FakeMealDao : MealDao {
        val meals = mutableListOf<MealEntryEntity>()
        val foods = mutableListOf<FoodEntity>()
        var transactionalInsertCalls = 0
        var batchTransactionalInsertCalls = 0
        var directInsertMealCalls = 0
        var readQueryCalls = 0
        var frequencyQueryCalls = 0
        var dateRangeQueryCalls = 0
        var recentFoodsQueryCalls = 0
        var lastRecentFoodsLimit: Int? = null

        override fun insertMealWithFoods(meal: MealEntryEntity, foods: List<FoodEntity>) {
            // Record the composite entry point, then apply the same state changes the
            // primitives would (without touching the direct-call counter).
            transactionalInsertCalls++
            meals.removeAll { it.id == meal.id }
            meals.add(meal)
            this.foods.addAll(foods)
        }

        override fun insertMealsWithFoods(meals: List<MealEntryEntity>, foods: List<FoodEntity>) {
            batchTransactionalInsertCalls++
            meals.forEach { meal ->
                this.meals.removeAll { it.id == meal.id }
                this.meals.add(meal)
            }
            this.foods.addAll(foods)
        }

        override fun getMealsWithFoodsByProfileIdAndDate(profileId: String, date: String): List<MealWithFoods> {
            readQueryCalls++
            return meals.filter { it.profileId == profileId && it.date == date }.map { meal ->
                val associatedFoods = foods.filter { it.mealId == meal.id }
                MealWithFoods(meal, associatedFoods)
            }
        }

        override fun getMealsWithFoodsByProfileId(profileId: String): List<MealWithFoods> {
            readQueryCalls++
            return meals.filter { it.profileId == profileId }.map { meal ->
                val associatedFoods = foods.filter { it.mealId == meal.id }
                MealWithFoods(meal, associatedFoods)
            }
        }

        override fun getMealsWithFoodsByProfileIdAndDateRange(
            profileId: String,
            fromDate: String,
            toDate: String
        ): List<MealWithFoods> {
            readQueryCalls++
            dateRangeQueryCalls++
            return meals.filter {
                it.profileId == profileId && it.date >= fromDate && it.date <= toDate
            }.map { meal ->
                val associatedFoods = foods.filter { it.mealId == meal.id }
                MealWithFoods(meal, associatedFoods)
            }
        }

        override fun getFoodFrequencies(profileId: String): List<FoodFrequencyRow> {
            readQueryCalls++
            frequencyQueryCalls++
            val profileMealIds = meals.filter { it.profileId == profileId }.map { it.id }.toSet()
            return foods.filter { it.mealId in profileMealIds && it.name.isNotBlank() }
                .groupingBy { it.name.trim().lowercase() }
                .eachCount()
                .map { (name, count) -> FoodFrequencyRow(foodName = name, count = count) }
        }

        override fun getRecentFoods(profileId: String, limit: Int): List<FoodEntity> {
            readQueryCalls++
            recentFoodsQueryCalls++
            lastRecentFoodsLimit = limit
            val profileMealsById = meals.filter { it.profileId == profileId }.associateBy { it.id }
            return foods
                .mapNotNull { food ->
                    val meal = profileMealsById[food.mealId] ?: return@mapNotNull null
                    if (food.weight <= 0.0 || food.name.isBlank()) return@mapNotNull null
                    meal to food
                }
                .sortedWith(
                    compareByDescending<Pair<MealEntryEntity, FoodEntity>> { it.first.date }
                        .thenByDescending { it.first.time }
                        .thenByDescending { it.second.id }
                )
                .distinctBy { it.second.name.trim().lowercase() }
                .take(limit)
                .map { it.second }
        }

        override fun insertMeal(meal: MealEntryEntity) {
            directInsertMealCalls++
            meals.removeAll { it.id == meal.id }
            meals.add(meal)
        }

        override fun insertMeals(meals: List<MealEntryEntity>) {
            directInsertMealCalls += meals.size
            meals.forEach { meal ->
                this.meals.removeAll { it.id == meal.id }
                this.meals.add(meal)
            }
        }

        override fun insertFoods(foods: List<FoodEntity>) {
            this.foods.addAll(foods)
        }

        override fun deleteMeal(id: String, profileId: String) {
            val removed = meals.removeAll { it.id == id && it.profileId == profileId }
            // Mirror real SQLite FK CASCADE: deleting the parent removes its foods.
            if (removed) {
                foods.removeAll { it.mealId == id }
            }
        }
    }
}
