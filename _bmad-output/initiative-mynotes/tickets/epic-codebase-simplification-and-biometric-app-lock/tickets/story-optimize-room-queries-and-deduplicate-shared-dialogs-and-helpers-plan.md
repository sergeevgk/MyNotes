---
title: 'Optimize Room Queries & Deduplicate Shared Dialogs/Helpers'
type: refactor
ticket: 4
created: '2026-12-10'
status: built
baseline_revision: 'fd5e539980a0639f56c7a87b6800dc1829bcd7a7'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - docs/codebase-simplification-plan.md
  - _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E06-REQ-08, E06-REQ-09, E06-REQ-10, INV-1, INV-2, INV-3, INV-4

**Problem:** `MealRepository` writes execute discarded post-write `SELECT`s and log recipe ingredients in N separate transactions; recipe ID lookup, custom food search boost, and date-bounded log exports scan whole Room tables in Kotlin; and food-quantity dialogs, scroll-cap code, formatters, `NewRecipeIngredient`, backup SQLite helpers, and `SettingsViewModel` baseline updates are duplicated.

**Approach:** Make `MealRepository` writes and their UseCases return `Unit` with a single-`@Transaction` batch `logFoodEntries` path, replace the 3 whole-table scans with targeted Room `@Query` methods, and consolidate the duplicated dialogs, models, and helpers across presentation, domain, and backup layers without altering the Room v5 schema.

## Boundaries & Constraints

**Always:**
- `INV-1`: Keep `AppDatabase` at `version = 5`, `exportSchema = true`, and `BackupDatabaseUseCase.EXPECTED_USER_VERSION = 5` / `REQUIRED_TABLES` unchanged (no entity, column, or index changes).
- `INV-2`: Keep `domain/` pure Kotlin with zero `android.*` or `androidx.*` imports.
- `INV-3`: Keep `AppModule.kt` as the sole Koin DI root and retain `BundledSQLiteDriver()` on `FoodCatalogDatabase`.
- `INV-4`: Verify with `testDebugUnitTest`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest`; never launch an Android emulator.
- Preserve Nutrition/Notes domain isolation (`AD-10`) and `MealRepository.getMealEntries()` (still used by `FoodSearchViewModel.recentFoods()`).
- Preserve async `view.post` lifecycle safety in the shared scroll-height helper (`isAdded && scroll.isAttachedToWindow`).

**Never:**
- Never add new validation layers, double-tap guards on synchronous Room writes, rotation bundles, or TalkBack prose.
- Never reach into later epic tickets: `6.5` (prune obsolete tests & consolidate retained suites) or `6.6` (rename `myfoodtracker` package/paths to `mynotes`).

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| E06-REQ-08 | Single meal write (`deleteMealEntry`, `logQuickAdd`, `logFoodEntry`, `restoreMealEntry`) | Valid input, active session | Persists mutation, returns `Unit`, 0 post-write `SELECT`s | Null session returns `Unit` without DB write |
| E06-REQ-08 | Batch recipe log (`LogRecipeUseCase`) | Recipe with N ingredients | Calls `MealRepository.logFoodEntries` once (1 `@Transaction`, 0 `SELECT`s); returns `N` | Empty ingredients / invalid args still rejected at UseCase boundary |
| E06-REQ-09 | Recipe ID lookup | `recipeId` + active session | Calls `RecipeDao.getRecipeWithIngredientsById(id, profileId)` directly | Missing ID or null session returns `null` |
| E06-REQ-09 | Custom food frequency boost | Search with custom results | Calls `MealDao.getFoodFrequencies(profileId)` (`GROUP BY LOWER(TRIM(f.name))`) | Null session returns `emptyMap()`; no custom results skips query |
| E06-REQ-09 | Date-bounded log export | `[from, to]` ISO dates | Queries `MealDao` (`date BETWEEN`) & `WaterLogDao` (`logged_date BETWEEN`) | Keep ISO parse/range guard in `ExportLogsUseCase` for malformed DB rows |
| E06-REQ-10 | Unified food quantity dialog | `showMealSlot = true` vs `false` | Shows/hides `til_log_food_slot`; uses matching title; passes `slot` or `null` to `Listener` | Rejects `null`, `!isFinite()`, `<= 0` quantity with inline error |
| E06-REQ-10 | Merged `RecipeIngredient` | `fromFoodItem(food, qty, unit)` | Produces `RecipeIngredient(id = 0, ...)` with scaled macros | Same macro scaling & rounding behavior |
| E06-REQ-10 | Shared backup SQLite helpers | Backup or cold-start restore | Shared `isIntegrityOk`, `deleteSidecars`, `stagingDirectory`, `discardStagedRestore`, `copyFileWithSync` | Identical error/logging semantics |

</frozen-after-approval>

## Code Map

- `app/src/main/java/com/example/myfoodtracker/data/db/MealDao.kt` -- add `insertMeals`, `@Transaction insertMealsWithFoods`, `FoodFrequencyRow` + `getFoodFrequencies` (`f.mealId = m.id`), and `@Transaction getMealsWithFoodsByProfileIdAndDateRange` (`date BETWEEN`).
- `app/src/main/java/com/example/myfoodtracker/data/db/RecipeDao.kt` -- add `@Transaction getRecipeWithIngredientsById(id, profileId)`.
- `app/src/main/java/com/example/myfoodtracker/data/db/WaterLogDao.kt` -- add `getWaterLogsByProfileIdAndDateRange` (`logged_date BETWEEN`).
- `app/src/main/java/com/example/myfoodtracker/domain/model/FoodEntryInput.kt` (new, pure Kotlin) -- input data class for `MealRepository.logFoodEntries`.
- `app/src/main/java/com/example/myfoodtracker/domain/repository/MealRepository.kt` & `data/repository/MealRepositoryImpl.kt` -- change 4 writes to `: Unit`, add `logFoodEntries`, `getFoodFrequencies`, `getMealEntriesByDateRange`; hoist `TIME_FORMATTER` to `companion object`.
- `app/src/main/java/com/example/myfoodtracker/domain/repository/WaterRepository.kt` & `data/repository/WaterRepositoryImpl.kt` -- add `getWaterLogsByDateRange`.
- `app/src/main/java/com/example/myfoodtracker/data/repository/RecipeRepositoryImpl.kt` -- use `recipeDao.getRecipeWithIngredientsById`; replace `NewRecipeIngredient` with `RecipeIngredient`.
- `app/src/main/java/com/example/myfoodtracker/domain/usecase/` -- `DeleteMealEntryUseCase`, `LogQuickAddUseCase`, `LogFoodEntryUseCase`, `RestoreMealEntryUseCase` (`: Unit`); `LogRecipeUseCase` (batch `logFoodEntries`); `SearchFoodUseCase` (`getFoodFrequencies`); `ExportLogsUseCase` (date-range queries); `SaveRecipeUseCase` (`RecipeIngredient`).
- `app/src/main/java/com/example/myfoodtracker/domain/model/Recipe.kt` -- delete `NewRecipeIngredient`; move `fromFoodItem` to `RecipeIngredient.Companion`.
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/search/LogFoodQuantityDialogFragment.kt` & `res/layout/dialog_log_food_quantity.xml` -- unify with `showMealSlot: Boolean` + title arg + `Listener.onFoodQuantityConfirmed(food, quantity, unit, slot: String?)`; delete `presentation/ui/recipe/RecipeIngredientQuantityDialogFragment.kt` and `res/layout/dialog_recipe_ingredient_quantity.xml`.
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/dashboard/DashboardFragment.kt` & `presentation/ui/recipe/RecipeBuilderFragment.kt` -- wire unified `LogFoodQuantityDialogFragment`; reuse `RecipeDetailFormatter.formatQuantity` in `DashboardFragment` and `RecipeIngredientAdapter`.
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/recipe/` -- extract `capIngredientScrollHeight()` helper used by `LogRecipeDialogFragment` and `RecipeDetailDialogFragment`; update `RecipeIngredientAdapter` & `RecipeBuilderViewModel` to `RecipeIngredient`.
- `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/DashboardViewModel.kt` -- reuse `DailyEntryDateFormatter.formatHeaderDate(date)`.
- `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/SettingsViewModel.kt` -- deduplicate `onBaselineCycleLengthChanged` & `onBaselinePeriodDurationChanged` via one private helper.
- `app/src/main/java/com/example/myfoodtracker/data/backup/BackupSqliteHelpers.kt` (new, `internal object`) -- extract shared helpers from `DatabaseBackupManager.kt` and `PendingRestoreApplier.kt`.
- `app/src/test/` -- update fakes and assertions in `MealRepositoryImplTest`, `RecipeRepositoryImplTest`, `RecipeIngredientLinkRemapperTest`, `WaterRepositoryImplTest`, `LogFoodEntryUseCaseTest`, `LogQuickAddUseCaseTest`, `RestoreMealEntryUseCaseTest`, `LogRecipeUseCaseTest`, `SearchFoodUseCaseTest`, `ExportLogsUseCaseTest`, `GetMealEntriesByDateUseCaseTest`, `GetWaterTotalUseCaseTest`, `LogWaterUseCaseTest`, `DashboardViewModelTest`, `FoodSearchViewModelTest`, `RecipeViewModelTest`, `SettingsViewModelTest`, `RecipeTest`, `RecipeQueryUseCasesTest`, `SaveRecipeUseCaseTest`, `RecipeBuilderViewModelTest`.

## Tasks & Acceptance

**Execution:**
- [x] `MealDao.kt`, `MealRepository.kt`, `MealRepositoryImpl.kt`, `FoodEntryInput.kt`, and meal write UseCases (`DeleteMealEntryUseCase`, `LogQuickAddUseCase`, `LogFoodEntryUseCase`, `RestoreMealEntryUseCase`, `LogRecipeUseCase`) -- convert writes to `: Unit` with zero post-write `SELECT`s, add single-`@Transaction` `logFoodEntries`, hoist `TIME_FORMATTER` -- implements E06-REQ-08.
- [x] `RecipeDao.kt`, `RecipeRepositoryImpl.kt`, `MealDao.kt`, `WaterLogDao.kt`, `WaterRepository.kt`, `WaterRepositoryImpl.kt`, `SearchFoodUseCase.kt`, `ExportLogsUseCase.kt` -- add and wire targeted SQL queries for recipe ID lookup, custom food frequencies, and date-bounded exports -- implements E06-REQ-09.
- [x] `LogFoodQuantityDialogFragment.kt`, `DashboardFragment.kt`, `RecipeBuilderFragment.kt`, and delete `RecipeIngredientQuantityDialogFragment.kt` + `dialog_recipe_ingredient_quantity.xml` -- unify quantity dialogs with `showMealSlot` parameter -- implements E06-REQ-10.
- [x] `Recipe.kt`, `RecipeRepository.kt`, `RecipeRepositoryImpl.kt`, `SaveRecipeUseCase.kt`, `RecipeBuilderViewModel.kt`, `RecipeBuilderFragment.kt`, `RecipeIngredientAdapter.kt`, `LogRecipeDialogFragment.kt`, `RecipeDetailDialogFragment.kt`, `DashboardViewModel.kt`, `SettingsViewModel.kt`, `BackupSqliteHelpers.kt`, `DatabaseBackupManager.kt`, `PendingRestoreApplier.kt` -- merge `NewRecipeIngredient` into `RecipeIngredient`, extract `capIngredientScrollHeight()` and `BackupSqliteHelpers`, reuse `RecipeDetailFormatter.formatQuantity` and `DailyEntryDateFormatter.formatHeaderDate`, and deduplicate `SettingsViewModel` baseline updates -- implements E06-REQ-10.
- [x] `app/src/test/` suites listed in Code Map -- update fakes/assertions for `Unit` meal writes, batch `logFoodEntries`, targeted SQL queries, and merged `RecipeIngredient`; add unit tests verifying 0 post-write `SELECT`s, single batch call in `LogRecipeUseCase`, and targeted DAO delegation in `RecipeRepositoryImplTest`, `MealRepositoryImplTest`, `WaterRepositoryImplTest` -- verifies E06-REQ-08, E06-REQ-09, E06-REQ-10.

**Acceptance Criteria:**
- E06-REQ-08: WHEN any `MealRepository` write or `LogRecipeUseCase` executes, the system shall return `Unit` (or ingredient count for `LogRecipeUseCase`) with 0 post-write `SELECT`s and 1 `@Transaction` for recipe logging.
- E06-REQ-09: WHEN looking up a recipe by ID, boosting custom food search results, or exporting a date range, the system shall execute targeted Room SQL queries instead of scanning full tables in Kotlin.
- E06-REQ-10: WHEN opening either food-logging or recipe-ingredient quantity modals, the system shall use the unified `LogFoodQuantityDialogFragment`, and duplicated scroll, formatter, `RecipeIngredient`, backup, and settings helpers shall be consolidated with `RecipeIngredientQuantityDialogFragment.kt` and `dialog_recipe_ingredient_quantity.xml` removed.
- INV-1/INV-2/INV-3/INV-4: `AppDatabase` stays at v5 with unchanged `BackupDatabaseUseCase` lockstep constants, `domain/` has zero Android/Room imports, `AppModule.kt` remains the single DI root with `BundledSQLiteDriver()`, and verification passes without an emulator.

## Implementation Notes

- Added pure-Kotlin `FoodEntryInput`, `BackupSqliteHelpers`, and `RecipeDialogExtensions.kt` (`DialogFragment.capIngredientScrollHeight` with `isAdded && scroll.isAttachedToWindow`).
- Converted `MealRepository` writes and UseCases to `: Unit` with 0 post-write `SELECT`s and 1-`@Transaction` `insertMealsWithFoods` batching in `LogRecipeUseCase`.
- Added targeted SQL queries in `RecipeDao`, `MealDao` (`f.mealId = m.id`), and `WaterLogDao`; unified `LogFoodQuantityDialogFragment`, merged `NewRecipeIngredient` into `RecipeIngredient`, reused `RecipeDetailFormatter.formatQuantity` / `DailyEntryDateFormatter.formatHeaderDate`, and deduplicated `SettingsViewModel` baseline updates.
- Verified with `.\gradlew.bat testDebugUnitTest` (57 suites / 548 tests, 0 failures) and `.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest`.

## Plan Change Log

## Review Triage Log

- Pass 1 (`quick`): 0 high, 0 medium, 0 low, 0 false, 0 maybe-false — no findings; all traced requirements (`E06-REQ-08`, `E06-REQ-09`, `E06-REQ-10`), invariants (`INV-1`–`INV-4`), and `AGENTS.md` rules verified.

## Design Notes

- **Exact FK column name in `foods`:** `FoodEntity.kt` defines `val mealId: String` without `@ColumnInfo`, so the join in `MealDao.getFoodFrequencies` MUST use `f.mealId = m.id` (not `f.meal_id`).
- **Scroll-cap lifecycle guard:** `DialogFragment` built via `onCreateDialog` has `view == null`; check `isAdded && scroll.isAttachedToWindow` inside `scroll.post { ... }` rather than `view != null`.
- **Unified `LogFoodQuantityDialogFragment`:** Parameterize `newInstance(food: FoodItem, showMealSlot: Boolean = true, @StringRes titleRes: Int = R.string.log_food_quantity_title)` and keep `!quantity.isFinite()` check. `Listener.onFoodQuantityConfirmed(food: FoodItem, quantity: Double, unit: ServingUnit, slot: String?)` passes selected slot when `showMealSlot == true` and `null` otherwise.
- **`BackupSqliteHelpers`:** Keep as `internal object` in `com.example.myfoodtracker.data.backup` (no Koin registration needed; `PendingRestoreApplier` runs pre-Koin).
- **`LogRecipeUseCase` batching:** Pass `List<FoodEntryInput>` (pure Kotlin in `domain/model/`) to `MealRepository.logFoodEntries(entries, mealSlot, date)` so `MealRepositoryImpl` builds all `MealEntryEntity` + `FoodEntity` rows with one `LocalTime.now().format(TIME_FORMATTER)` and commits via `mealDao.insertMealsWithFoods(meals, foods)`.

## Verification

**Commands:**
- `.\gradlew.bat testDebugUnitTest` -- expected: BUILD SUCCESSFUL, all JVM unit tests pass.
- `.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest` -- expected: BUILD SUCCESSFUL, both APKs assemble cleanly.

**Manual checks (if no CLI):**
- On a physical Android 15+ device (no emulator per INV-4): smoke-test logging a food item (with meal slot dropdown), adding a recipe ingredient (without meal slot dropdown), logging a multi-ingredient recipe, searching custom foods, and running `connectedDebugAndroidTest` (including `RecipeDaoTest`).
