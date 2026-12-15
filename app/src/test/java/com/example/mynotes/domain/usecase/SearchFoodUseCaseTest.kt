package com.example.mynotes.domain.usecase

import com.example.mynotes.data.dao.FtsQueryBuilder
import com.example.mynotes.domain.model.Food
import com.example.mynotes.domain.model.FoodEntryInput
import com.example.mynotes.domain.model.FoodItem
import com.example.mynotes.domain.model.MealEntry
import com.example.mynotes.domain.repository.FoodCatalogRepository
import com.example.mynotes.domain.repository.MealRepository
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class SearchFoodUseCaseTest {

    private lateinit var fakeRepository: FakeFoodCatalogRepository
    private lateinit var fakeMealRepository: FakeMealRepository
    private lateinit var useCase: SearchFoodUseCase

    @Before
    fun setUp() {
        fakeRepository = FakeFoodCatalogRepository()
        fakeMealRepository = FakeMealRepository()
        useCase = SearchFoodUseCase(fakeRepository, fakeMealRepository)
    }

    @Test
    fun invoke_validQuery_delegatesQueryLimitAndReturnsRepositoryResults() {
        fakeRepository.results = listOf(
            foodItem(1L, "Chicken Breast"),
            foodItem(2L, "Chicken Broth")
        )

        // Default limit (30) is delegated when none is given.
        useCase("chick bre")

        assertEquals("chick bre", fakeRepository.lastQuery)
        assertEquals(30, fakeRepository.lastLimit)

        // An explicit limit is delegated unchanged.
        useCase("apple", 10)
        assertEquals("apple", fakeRepository.lastQuery)
        assertEquals(10, fakeRepository.lastLimit)

        // Repository results are returned as-is.
        val results = useCase("chick")

        assertEquals(2, results.size)
        assertEquals("Chicken Breast", results[0].name)
        assertEquals("Chicken Broth", results[1].name)
    }

    private fun foodItem(id: Long, name: String) = FoodItem(
        id = id,
        name = name,
        brand = null,
        barcode = null,
        isCustom = false,
        calories = 100.0,
        proteinG = 10.0,
        carbsG = 5.0,
        fatG = 2.0,
        fiberG = 1.0,
        sugarG = 1.0,
        sodiumMg = 50.0
    )

    private fun customFoodItem(id: Long, name: String) = foodItem(id, name).copy(isCustom = true)

    private fun loggedEntry(id: String, vararg names: String) = MealEntry(
        id = id,
        title = "BREAKFAST",
        date = "2026-10-05",
        time = "08:00",
        foods = names.map { mealName ->
            com.example.mynotes.domain.model.Food(
                name = mealName,
                weight = 100.0,
                calories = 100.0,
                carbs = 5.0,
                fat = 2.0,
                protein = 10.0,
                fiber = 1.0
            )
        }
    )

    @Test
    fun invoke_customLoggedFiveTimes_outranksSeeded() {
        fakeRepository.results = listOf(
            foodItem(1L, "Whey Protein"),
            customFoodItem(2L, "Whey Protein Custom")
        )
        fakeMealRepository.storedEntries = listOf(
            loggedEntry("m1", "Whey Protein Custom"),
            loggedEntry("m2", "Whey Protein Custom"),
            loggedEntry("m3", "Whey Protein Custom"),
            loggedEntry("m4", "Whey Protein Custom"),
            loggedEntry("m5", "Whey Protein Custom")
        )

        val results = useCase("whey protein")

        assertEquals(2, results.size)
        assertEquals(2L, results[0].id)
        assertTrue(results[0].isCustom)
        assertEquals(1L, results[1].id)
    }

    @Test
    fun invoke_noHistory_preservesDaoOrder() {
        fakeRepository.results = listOf(
            foodItem(1L, "Chicken Breast"),
            foodItem(2L, "Chicken Broth")
        )

        val results = useCase("chick")

        assertEquals(2, results.size)
        assertEquals(1L, results[0].id)
        assertEquals(2L, results[1].id)
        assertFalse(fakeMealRepository.historyRead)
    }

    @Test
    fun invoke_moreFrequentCustom_outranksLessFrequentCustom() {
        fakeRepository.results = listOf(
            customFoodItem(1L, "Rare Mix"),
            customFoodItem(2L, "Daily Shake")
        )
        fakeMealRepository.storedEntries = listOf(
            loggedEntry("m1", "Rare Mix"),
            loggedEntry("m2", "Daily Shake"),
            loggedEntry("m3", "Daily Shake"),
            loggedEntry("m4", "Daily Shake")
        )

        val results = useCase("mix")

        assertEquals(2L, results[0].id)
        assertEquals(1L, results[1].id)
    }

    @Test
    fun invoke_seededLoggedOften_stillBelowCustom() {
        fakeRepository.results = listOf(
            foodItem(1L, "Oats"),
            customFoodItem(2L, "Oats")
        )
        fakeMealRepository.storedEntries = listOf(
            loggedEntry("m1", "Oats"),
            loggedEntry("m2", "Oats"),
            loggedEntry("m3", "Oats")
        )

        val results = useCase("oats")

        assertEquals(2L, results[0].id)
        assertTrue(results[0].isCustom)
    }

    @Test
    fun invoke_emptyMealHistory_customRanksAboveSeeded() {
        fakeRepository.results = listOf(
            foodItem(1L, "Apple Pie"),
            customFoodItem(2L, "Apple Pie Custom")
        )
        fakeMealRepository.storedEntries = emptyList()

        val results = useCase("apple")

        assertEquals(2, results.size)
        assertEquals(2L, results[0].id)
        assertTrue(results[0].isCustom)
        assertEquals(1L, results[1].id)
        assertFalse(results[1].isCustom)
    }

    @Test
    fun invoke_mealHistoryBlankNames_filteredOutWithoutCrashing() {
        fakeRepository.results = listOf(
            foodItem(1L, "Oats"),
            customFoodItem(2L, "Oats")
        )
        fakeMealRepository.storedEntries = listOf(
            loggedEntry("m1", "   "),
            loggedEntry("m2", "")
        )

        val results = useCase("oats")

        assertEquals(2L, results[0].id)
        assertTrue(results[0].isCustom)
    }

    @Test
    fun invoke_blankQuery_returnsEmptyWithoutReadingHistory() {
        assertTrue(useCase("   ").isEmpty())
        assertNull(fakeRepository.lastQuery)
        assertFalse(fakeMealRepository.historyRead)
    }

    @Test
    fun recentFoods_rescalesMacrosPer100g() {
        fakeMealRepository.recentFoodsResult = listOf(
            Food(
                name = "Chicken Breast",
                weight = 200.0,
                calories = 300.0,
                carbs = 20.0,
                fat = 10.0,
                protein = 40.0,
                fiber = 4.0
            )
        )

        val recent = useCase.recentFoods()

        assertEquals(1, recent.size)
        val item = recent[0]
        assertEquals(0L, item.id)
        assertEquals("Chicken Breast", item.name)
        assertFalse(item.isCustom)
        assertEquals(150.0, item.calories, 0.001)
        assertEquals(20.0, item.proteinG, 0.001)
        assertEquals(10.0, item.carbsG, 0.001)
        assertEquals(5.0, item.fatG, 0.001)
        assertEquals(2.0, item.fiberG, 0.001)
    }

    @Test
    fun recentFoods_deduplicatesCaseAndWhitespaceAndExcludesInvalidRows() {
        fakeMealRepository.recentFoodsResult = listOf(
            Food(name = "  Banana ", weight = 120.0, calories = 108.0, carbs = 27.6, fat = 0.36, protein = 1.32, fiber = 3.12),
            Food(name = "Zero Weight", weight = 0.0, calories = 50.0, carbs = 0.0, fat = 0.0, protein = 0.0, fiber = 0.0),
            Food(name = "Negative Weight", weight = -10.0, calories = 50.0, carbs = 0.0, fat = 0.0, protein = 0.0, fiber = 0.0),
            Food(name = "   ", weight = 100.0, calories = 50.0, carbs = 0.0, fat = 0.0, protein = 0.0, fiber = 0.0),
            Food(name = "banana", weight = 100.0, calories = 89.0, carbs = 23.0, fat = 0.3, protein = 1.1, fiber = 2.6),
            Food(name = "Oats", weight = 50.0, calories = 190.0, carbs = 34.0, fat = 3.0, protein = 6.0, fiber = 4.0)
        )

        val recent = useCase.recentFoods(limit = 10)

        assertEquals(2, recent.size)
        assertEquals("  Banana ", recent[0].name)
        // Newest occurrence (120g -> 108 kcal) scaled to 100g = 90.0 kcal
        assertEquals(90.0, recent[0].calories, 0.001)
        assertEquals("Oats", recent[1].name)
        assertEquals(380.0, recent[1].calories, 0.001)
    }

    @Test
    fun recentFoods_clampsLimitBetweenOneAndTen() {
        fakeMealRepository.recentFoodsResult = (1..15).map { idx ->
            Food(name = "Food $idx", weight = 100.0, calories = 100.0, carbs = 10.0, fat = 2.0, protein = 5.0, fiber = 1.0)
        }

        val low = useCase.recentFoods(limit = 0)
        assertEquals(1, fakeMealRepository.lastRecentFoodsLimit)
        assertEquals(1, low.size)

        val high = useCase.recentFoods(limit = 25)
        assertEquals(10, fakeMealRepository.lastRecentFoodsLimit)
        assertEquals(10, high.size)
    }

    @Test
    fun recentFoods_emptyHistory_returnsEmptyList() {
        fakeMealRepository.recentFoodsResult = emptyList()

        assertTrue(useCase.recentFoods().isEmpty())
    }

    private class FakeMealRepository : MealRepository {
        var storedEntries: List<MealEntry> = emptyList()
        var recentFoodsResult: List<Food> = emptyList()
        var lastRecentFoodsLimit: Int? = null
        var historyRead = false

        override fun getMealEntries(): List<MealEntry> {
            throw UnsupportedOperationException("SearchFoodUseCase should use getFoodFrequencies")
        }

        override fun getMealEntriesByDate(date: String): List<MealEntry> =
            storedEntries.filter { it.date == date }

        override fun getMealEntriesByDateRange(fromDate: String, toDate: String): List<MealEntry> =
            emptyList()

        override fun getFoodFrequencies(): Map<String, Int> {
            historyRead = true
            return storedEntries
                .flatMap { it.foods }
                .filter { it.name.isNotBlank() }
                .groupingBy { it.name.trim().lowercase() }
                .eachCount()
        }

        override fun getRecentFoods(limit: Int): List<Food> {
            lastRecentFoodsLimit = limit
            return recentFoodsResult
        }

        override fun deleteMealEntry(id: String) = Unit
        override fun restoreMealEntry(entry: MealEntry) = Unit
        override fun logQuickAdd(
            name: String,
            calories: Double,
            proteinG: Double,
            carbsG: Double,
            fatG: Double,
            mealSlot: String,
            date: String
        ) = Unit

        override fun logFoodEntry(
            foodName: String,
            quantityGrams: Double,
            calories: Double,
            proteinG: Double,
            carbsG: Double,
            fatG: Double,
            fiberG: Double,
            mealSlot: String,
            date: String
        ) = Unit

        override fun logFoodEntries(
            entries: List<FoodEntryInput>,
            mealSlot: String,
            date: String
        ) = Unit
    }

    private class FakeFoodCatalogRepository : FoodCatalogRepository {
        var lastQuery: String? = null
        var lastLimit: Int? = null
        var results: List<FoodItem> = emptyList()

        override fun search(query: String, limit: Int): List<FoodItem> {
            // Mirrors the real FoodCatalogRepositoryImpl contract by applying
            // the real FtsQueryBuilder rule: input with no searchable terms
            // (blank/punctuation-only) yields emptyList() without hitting the DAO.
            if (FtsQueryBuilder.build(query) == null) return emptyList()
            lastQuery = query
            lastLimit = limit
            return results
        }

        override fun createCustomFood(
            name: String,
            brand: String?,
            baseServingSize: Double,
            baseServingUnit: String,
            calories: Double,
            proteinG: Double,
            carbsG: Double,
            fatG: Double,
            fiberG: Double,
            sugarG: Double,
            sodiumMg: Double
        ): FoodItem = FoodItem(
            id = 99L,
            name = name,
            brand = brand,
            barcode = null,
            isCustom = true,
            calories = calories,
            proteinG = proteinG,
            carbsG = carbsG,
            fatG = fatG,
            fiberG = fiberG,
            sugarG = sugarG,
            sodiumMg = sodiumMg,
            baseServingSize = baseServingSize,
            baseServingUnit = baseServingUnit
        )
    }
}
