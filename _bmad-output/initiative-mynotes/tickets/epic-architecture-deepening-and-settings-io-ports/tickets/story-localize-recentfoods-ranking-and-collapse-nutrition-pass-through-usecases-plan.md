---
title: 'Localize recentFoods Ranking and Collapse Nutrition Pass-Through UseCases'
type: refactor
ticket: '3'
created: '2026-12-15'
status: built
baseline_revision: '4107fd83c35cdaf1116bed697ac6c54c2694cd28'
route: 'full'
route_source: 'auto'
risk: 'low'
review: 'quick'
review_source: 'pinned'
lenses_ran: ['quick']
review_loop_iteration: 0
context:
  - _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
  - AGENTS.md
  - app/src/main/java/com/example/mynotes/presentation/viewmodel/DashboardViewModel.kt
  - app/src/main/java/com/example/mynotes/presentation/viewmodel/FoodSearchViewModel.kt
  - app/src/main/java/com/example/mynotes/domain/usecase/SearchFoodUseCase.kt
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E08-REQ-07, E08-REQ-08, INV-1, INV-2, INV-3, INV-5

**Problem:** `FoodSearchViewModel` injects `MealRepository` directly to run a whole-table meal scan (`getMealEntries()`), sort, deduplicate, and rescale recent foods in the presentation layer, while 8 Nutrition/Session UseCases are trivial 1-line pass-through wrappers that bloat `AppModule.kt` and ViewModel constructors.

**Approach:** Move recent-food retrieval behind a targeted `MealDao.getRecentFoods` SQL query exposed via `MealRepository.getRecentFoods(limit)` and host deduplication, limit clamping, and per-100g macro rescaling in `SearchFoodUseCase.recentFoods(limit)`, removing `MealRepository` from `FoodSearchViewModel`. Delete all 8 1-line pass-through UseCases, wire `DashboardViewModel`, `RecipeViewModel`, and `SettingsViewModel` directly to their `domain/repository/*` interfaces, and update `AppModule.kt` and JVM unit tests.

## Boundaries & Constraints

**Always:** INV-1 (`AppDatabase` stays at `version = 5`, `exportSchema = true`, `BackupDatabaseUseCase` lockstep constants and `meals`/`foods` table schemas/indices untouched); INV-2 (zero `android.*`/`androidx.*` imports in `domain/`); INV-3 (keep Nutrition repositories/models strictly decoupled from `DailyEntry`/`PeriodLog` with zero Nutrition regression `R14`); INV-5 (verify via `testDebugUnitTest`, `:app:assembleDebug`, `:app:assembleDebugAndroidTest`; no emulator runs). Register all Koin bindings centrally in `AppModule.kt`.

**Never:** Do not alter FTS5 search behavior/latency (`AD-8`) or `SearchFoodUseCase.invoke(query, limit)` blank-query/frequency-boost semantics; do not touch `LogFoodEntryUseCase`, `LogQuickAddUseCase`, `LogRecipeUseCase`, `CreateCustomFoodUseCase`, `SaveRecipeUseCase`, or any Nutrition UI layouts/`FoodSearchBottomSheet.kt`; do not add Room schema/index migrations.

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| E08-REQ-07 | Recent foods deduplication & ordering | Multiple logged meals across dates/times with repeated food names (different case/whitespace) | Returns newest occurrence per `name.trim().lowercase()`, ordered newest-first, capped to `limit.coerceIn(1, 10)` | `limit < 1` clamped to 1; `limit > 10` clamped to 10 |
| E08-REQ-07 | Per-100g macro rescaling | Logged `Food` with `weight = 200.0`, `calories = 300.0`, `protein = 40.0`, `carbs = 20.0`, `fat = 10.0`, `fiber = 4.0` | Returns `FoodItem` scaled by `100.0 / weight` (`150.0` kcal, `20.0`g P, `10.0`g C, `5.0`g F, `2.0`g fiber, `isCustom = false`, `id = 0L`) | Zero/negative `weight` or blank `name` rows excluded |
| E08-REQ-07 | No active profile or no meals | `sessionRepository.getActiveProfileId() == null` or empty `meals`/`foods` | `MealRepositoryImpl.getRecentFoods` and `SearchFoodUseCase.recentFoods` return `emptyList()` | No error expected |
| E08-REQ-08 | ViewModel direct repository calls | `DashboardViewModel`, `RecipeViewModel`, `SettingsViewModel` meal/water/recipe/logout actions | Identical state updates and side effects via `MealRepository`, `WaterRepository`, `RecipeRepository`, `SessionRepository` | Existing error handling preserved |

</frozen-after-approval>

## Code Map

- `app/src/main/java/com/example/mynotes/data/db/MealDao.kt` (lines 28–38) -- add targeted `@Query` `getRecentFoods(profileId: String, limit: Int): List<FoodEntity>` using SQLite `ROW_NUMBER() OVER (PARTITION BY LOWER(TRIM(f.name)) ORDER BY m.date DESC, m.time DESC, f.id DESC)` (`minSdk = 35`).
- `app/src/main/java/com/example/mynotes/domain/repository/MealRepository.kt` (lines 6–11) -- add `fun getRecentFoods(limit: Int = 10): List<Food>`.
- `app/src/main/java/com/example/mynotes/data/repository/MealRepositoryImpl.kt` (lines 21–35) -- implement `getRecentFoods(limit)` guarding `activeProfileId ?: return emptyList()`, passing `limit.coerceIn(1, 10)` to `mealDao.getRecentFoods(...)`, and mapping `FoodEntity` to domain `Food`.
- `app/src/main/java/com/example/mynotes/domain/usecase/SearchFoodUseCase.kt` (lines 7–27) -- add `fun recentFoods(limit: Int = 10): List<FoodItem>` performing defensive positive-weight/non-blank filter, case-insensitive deduplication, `limit.coerceIn(1, 10)`, and per-100g macro rescaling. Keep `invoke(query, limit)` unchanged.
- `app/src/main/java/com/example/mynotes/presentation/viewmodel/FoodSearchViewModel.kt` (lines 12–85) -- remove `mealRepository` constructor param; delegate `search("")`, `loadInitial()`, and `recentFoods(limit)` to `searchFoodUseCase.recentFoods(...)`.
- Delete 8 pass-through UseCases in `app/src/main/java/com/example/mynotes/domain/usecase/`: `DeleteMealEntryUseCase.kt`, `GetMealEntriesByDateUseCase.kt`, `RestoreMealEntryUseCase.kt`, `GetWaterTotalUseCase.kt`, `LogWaterUseCase.kt`, `GetRecipesUseCase.kt`, `DeleteRecipeUseCase.kt`, `LogoutUseCase.kt`.
- `app/src/main/java/com/example/mynotes/presentation/viewmodel/DashboardViewModel.kt` (lines 28–38, 63, 66, 97, 126, 137, 143) -- replace 6 deleted UseCases with `mealRepository: MealRepository` and `waterRepository: WaterRepository` (`sessionRepository` already injected).
- `app/src/main/java/com/example/mynotes/presentation/viewmodel/RecipeViewModel.kt` (lines 11–15, 28, 32) -- replace `getRecipesUseCase` and `deleteRecipeUseCase` with `recipeRepository: RecipeRepository`.
- `app/src/main/java/com/example/mynotes/presentation/viewmodel/SettingsViewModel.kt` (lines 27–33, 222) -- drop `logoutUseCase`; call `sessionRepository.clearSession()`.
- `app/src/main/java/com/example/mynotes/di/AppModule.kt` (lines 29–48, 139–150, 171–179) -- remove 8 deleted UseCase imports/factories; update `DashboardViewModel` (5 args), `RecipeViewModel` (2 args), `FoodSearchViewModel` (2 args), `SettingsViewModel` (4 args).
- Tests: update `MealRepositoryImplTest.kt`, `SearchFoodUseCaseTest.kt`, `FoodSearchViewModelTest.kt`, `DashboardViewModelTest.kt`, `RecipeViewModelTest.kt`, `SettingsViewModelTest.kt`, plus add `getRecentFoods` override on the 7 remaining `FakeMealRepository` test fakes (`ExportLogsUseCaseTest`, `LogFoodEntryUseCaseTest`, `LogQuickAddUseCaseTest`, `LogRecipeUseCaseTest`, `DashboardViewModelTest`, `DataPortabilityViewModelTest`, `RecipeViewModelTest`).
- Do not change: `AppDatabase.kt`, `FoodEntity.kt`, `MealEntryEntity.kt`, `BackupDatabaseUseCase.kt`, `FoodSearchBottomSheet.kt`, `app/src/androidTest/` (zero references).

## Tasks & Acceptance

**Execution:**
- [x] `app/src/main/java/com/example/mynotes/data/db/MealDao.kt` -- add `getRecentFoods(profileId: String, limit: Int): List<FoodEntity>` CTE/window query filtering `weight > 0` and non-blank `name`, deduplicating by `LOWER(TRIM(f.name))` newest-first -- E08-REQ-07, INV-1.
- [x] `app/src/main/java/com/example/mynotes/domain/repository/MealRepository.kt` & `data/repository/MealRepositoryImpl.kt` -- add and implement `getRecentFoods(limit: Int = 10): List<Food>` with active-profile guard and `FoodEntity` mapping -- E08-REQ-07, INV-2.
- [x] `app/src/main/java/com/example/mynotes/domain/usecase/SearchFoodUseCase.kt` -- add `recentFoods(limit: Int = 10): List<FoodItem>` with defensive filter/dedup/clamp and per-100g macro rescaling, leaving `invoke(query, limit)` untouched -- E08-REQ-07.
- [x] `app/src/main/java/com/example/mynotes/presentation/viewmodel/FoodSearchViewModel.kt` -- remove `MealRepository` dependency and delegate recent-food loading to `searchFoodUseCase.recentFoods(...)` -- E08-REQ-07.
- [x] `app/src/main/java/com/example/mynotes/domain/usecase/` -- delete all 8 pass-through UseCase files -- E08-REQ-08.
- [x] `app/src/main/java/com/example/mynotes/presentation/viewmodel/` (`DashboardViewModel.kt`, `RecipeViewModel.kt`, `SettingsViewModel.kt`) & `di/AppModule.kt` -- wire repositories directly, remove deleted UseCase bindings, and update ViewModel `get()` arg counts -- E08-REQ-07, E08-REQ-08.
- [x] `app/src/test/java/com/example/mynotes/` -- update `MealRepositoryImplTest`, `SearchFoodUseCaseTest` (cover I/O matrix: ordering/dedup, per-100g rescaling, zero-weight/blank filtering, limit clamping, empty state), `FoodSearchViewModelTest`, `DashboardViewModelTest`, `RecipeViewModelTest`, `SettingsViewModelTest`, and remaining `FakeMealRepository` overrides -- E08-REQ-07, E08-REQ-08, INV-5.

**Acceptance Criteria:**
- E08-REQ-07: WHEN `FoodSearchViewModel` is inspected, it shall have no `MealRepository` dependency, and `SearchFoodUseCase.recentFoods` shall return deduplicated, newest-first, per-100g scaled `FoodItem`s backed by `MealDao.getRecentFoods`.
- E08-REQ-08: WHEN `domain/usecase/` and `AppModule.kt` are inspected, none of the 8 pass-through UseCases shall exist or be bound, and `DashboardViewModel`, `RecipeViewModel`, and `SettingsViewModel` shall call `domain/repository/*` directly.
- INV-2: WHEN `domain/` imports are checked, zero `android.*` or `androidx.*` imports shall appear.
- INV-5: WHEN `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` runs, all unit tests and builds shall pass with zero regressions and no emulator invocation.

## Implementation Notes

- 2026-12-15 (dev): Implemented per plan across 28 files (+283/-182 lines). Added `MealDao.getRecentFoods` CTE/window query, `MealRepository.getRecentFoods(limit)` + `MealRepositoryImpl` mapping, and `SearchFoodUseCase.recentFoods(limit)` per-100g scaling/deduplication; removed `MealRepository` from `FoodSearchViewModel`; deleted all 8 1-line pass-through UseCases and wired `DashboardViewModel`, `RecipeViewModel`, `SettingsViewModel`, and `AppModule.kt` directly to repositories; updated all affected JVM unit tests and fakes. Verified with `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` (all passed).

## Plan Change Log

## Review Triage Log

### 2026-12-15 — Review pass (quick lens)
- verdicts: 0 findings — high 0, medium 0, low 0, false 0, maybe-false 0
- findings: none. Verified all 28 changed/deleted files against E08-REQ-07, E08-REQ-08, INV-1, INV-2, INV-3, `AGENTS.md`, and `architecture-MyFoodTracker-2026-09-06.md`.

## Design Notes

SQLite window functions (`ROW_NUMBER() OVER (...)`) are natively supported on `minSdk = 35` (SQLite 3.44+). Keep `MealDao.getRecentFoods` returning `List<FoodEntity>` so `MealRepositoryImpl` reuses its existing `FoodEntity -> Food` mapping:

```sql
WITH ranked AS (
    SELECT f.id, f.mealId, f.name, f.weight, f.calories, f.carbs, f.fat, f.protein, f.fiber,
           m.date AS meal_date, m.time AS meal_time,
           ROW_NUMBER() OVER (
               PARTITION BY LOWER(TRIM(f.name))
               ORDER BY m.date DESC, m.time DESC, f.id DESC
           ) AS rn
    FROM foods f
    INNER JOIN meals m ON f.mealId = m.id
    WHERE m.profile_id = :profileId AND f.weight > 0 AND TRIM(f.name) != ''
)
SELECT id, mealId, name, weight, calories, carbs, fat, protein, fiber
FROM ranked WHERE rn = 1
ORDER BY meal_date DESC, meal_time DESC, id DESC
LIMIT :limit
```

Keep existing `FakeMealRepository` test fakes in place (adding the 1-line `getRecentFoods` override) rather than introducing a new shared fake outside this story's scope. Keep `MealRepository.getMealEntries()` intact to avoid churn across unrelated test suites.

## Verification

**Commands:**
- `.\gradlew.bat :app:testDebugUnitTest` -- expected: all JVM unit test suites pass with 0 failures/errors.
- `.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest` -- expected: BUILD SUCCESSFUL.
- Static check: confirm the 8 deleted UseCases have zero remaining references, `FoodSearchViewModel` has no `MealRepository` import/param, and `domain/` has zero `android.*`/`androidx.*` imports.

**Manual checks (INV-5, deferred to developer):**
- On a physical device: open Food Search (verify recent foods list loads newest-first with accurate per-100g macros and non-blank FTS5 search still works), log/delete/undo a meal and water on Dashboard, list/delete a recipe, and sign out from Settings.
