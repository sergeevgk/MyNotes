---
title: 'Strip Redundant UI Guards & Layered Input Re-Validation'
type: refactor
ticket: 3
created: '2026-12-09'
status: built
baseline_revision: '6c9a5d194d00'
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

**Traces:** E06-REQ-07, INV-2, INV-4

**Problem:** Presentation and domain layers carry ~32 synchronous `isAdded`/`_binding == null`/`isStateSaved` guards that can never fire from click listeners, `viewLifecycleOwner` observers, or launcher callbacks, plus 2x-4x re-validation of inputs already enforced by XML controls (`inputType="none"` slot dropdowns, `number`/`numberDecimal` quantity fields, `MaterialDatePicker` ranges, fixed chips) or by the DB-writing use cases.

**Approach:** Remove the redundant synchronous guards and duplicate validation layers while preserving every single-boundary check: `withEndAction` animator guards in `DashboardFragment`, empty/`"."`/`"0"` and upper-bound numeric checks, and validation in `SaveDailyRecordUseCase`, `SaveRecipeUseCase`, and `HistoricalImportParser`. Chip lowercase/trim normalization consolidates into `SaveDailyRecordUseCase` (+ `HistoricalImportParser`), simplifying `DailyEntryViewModel`. Update affected JVM tests so `testDebugUnitTest`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest` stay green.

## Boundaries & Constraints

**Always:**
- `INV-2`: Keep `domain/` pure Kotlin with zero Android imports.
- `INV-4`: Verify via `testDebugUnitTest`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest`; never launch an emulator.
- Preserve `withEndAction` `isAdded` guards in `DashboardFragment.playWaterTapFeedback()` and the async `view.post` / `Snackbar` async-path guards in `LogRecipeDialogFragment.capIngredientScrollHeight()`, `RecipeDetailDialogFragment`, and `DailyEntryBottomSheet.commitAndNotifyIfNeeded()`.
- Preserve empty/`"."`/`"0"` handling and upper-bound (100_000/10_000) numeric checks in `CreateCustomFoodDialogFragment` and `CreateCustomFoodUseCase`.
- Preserve single-boundary validation in `SaveDailyRecordUseCase`, `SaveRecipeUseCase`, `LogQuickAddUseCase`, `LogFoodEntryUseCase`, `LogRecipeUseCase`, and `HistoricalImportParser`.
- Never reach into later epic tickets: `6.4` (Room query optimization & dialog dedup) or `6.5` (test pruning & consolidation).

**Never:**
- Never add new validation layers, double-tap/in-flight guards on synchronous Room actions, rotation guards, or TalkBack prose.

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| E06-REQ-07 (guards) | Synchronous click listeners / observers / launcher callbacks | Fragment view alive | Handler runs without `isAdded`/`_binding` pre-checks; no behavior change | Compile + existing tests |
| E06-REQ-07 (guards) | `DashboardFragment.playWaterTapFeedback()` animator end | Fragment destroyed mid-animation | `withEndAction` guards retained; no crash | Manual check |
| E06-REQ-07 (sheet) | Tap calendar day | No sheet showing | `DailyEntryBottomSheet.show(childFragmentManager, TAG)` invoked directly | Compile |
| E06-REQ-07 (slots) | Meal slot from fixed dropdown | One of BREAKFAST/LUNCH/DINNER/SNACK | Value flows to use case; no `slot !in slots` UI check, no repo `require` | Use case require remains as boundary backstop |
| E06-REQ-07 (numeric) | `numberDecimal` input | `"."` / `"0"` / valid value | `null` -> inline error; `0` allowed where legal; no `isFinite()`/`< 0` dead branches | Use case range requires remain |
| E06-REQ-07 (dates) | Export range from `MaterialDatePicker` | `from <= to` guaranteed | No VM `isAfter` check or IAE catch; `ExportLogsUseCase.require` remains | Generic Exception catch retained |
| E06-REQ-07 (chips) | Chip keys / imported values | Mixed-case legacy values | `SaveDailyRecordUseCase` lowercases+trims; `DailyEntryViewModel` compares raw values | HistoricalImportParser already lowercases |

</frozen-after-approval>

## Code Map

- `presentation/ui/dashboard/DashboardFragment.kt` — remove synchronous `isAdded` guards (fragment-result listener, click listeners, bottom-sheet callbacks, quick-add dialog, undo snackbar action); drop quick-add `slot !in slots` check and dead `isFinite()`/`< 0` branches in `parseQuickAddMacro`; keep both `withEndAction` guards.
- `presentation/ui/calendar/CalendarFragment.kt` — replace `isStateSaved`/`findFragmentByTag` pre-check + `showNow` with plain `DailyEntryBottomSheet.show(childFragmentManager, TAG)`.
- `presentation/ui/settings/SettingsFragment.kt` — remove `positiveButton.isEnabled = false` before synchronous `stageRestore()`; drop `isAdded`/`_binding` guards from synchronous helper chain (`shareExport`, `startSaveToFile`, `startBackup`, `launchRestorePicker`, `validateAndAskToRestore`, `showRestoreError`, `announceBackupRestoreError`, `renderBackupRestoreError`, `showBackupRestoreError`, `hideBackupRestoreError`, `showBackupSuccess`, `launchImportPicker`, `showImportConfirmDialog` (isAdded part), `showSuccess`, `showMessage`); keep dialog `isShowing` state logic.
- `presentation/ui/recipe/RecipeBuilderFragment.kt` — remove synchronous guards and the `saveError` observer + `clearSaveError()` calls.
- `presentation/ui/recipe/RecipeListFragment.kt` — remove synchronous `isAdded` guards (keep blank-name fragment-result check).
- `presentation/ui/search/LogFoodQuantityDialogFragment.kt` — drop `slot !in slots` check and dead `isFinite()` branch.
- `presentation/ui/recipe/LogRecipeDialogFragment.kt` — drop `slot !in slots` check; keep async `view.post` `isAdded` guard.
- `presentation/ui/search/CreateCustomFoodDialogFragment.kt` — drop dead `isFinite()`/`< 0` branches (keep empty/`"."`/`0` and upper-bound surfacing via `CreateCustomFoodUseCase`).
- `presentation/viewmodel/DashboardViewModel.kt` — remove dead `try/catch(IllegalArgumentException)` wrappers in `logQuickAdd`/`logFoodEntry`.
- `presentation/viewmodel/RecipeBuilderViewModel.kt` — remove `saveError`/`clearSaveError` LiveData plumbing; `saveRecipe` delegates directly to `SaveRecipeUseCase`.
- `presentation/viewmodel/SettingsViewModel.kt` — drop `.trim()` on `number`-typed baseline inputs; remove export `from.isAfter(to)` check and dead IAE catch (plus `ERROR_INVALID_DATE_RANGE`).
- `presentation/viewmodel/CalendarViewModel.kt` — remove `clampYearMonth()` and unreachable `baseDays.isEmpty()` branch.
- `presentation/viewmodel/DailyEntryViewModel.kt` — drop `ignoreCase` comparisons in `toggleMood`/`toggleSleepQuality`/`toggleEnergyLevel` and trim/lowercase in `toSnapshot()`.
- `domain/usecase/CreateCustomFoodUseCase.kt` — remove UI-enforced name/brand `length <= 100` and unit whitelist checks (keep blank-name, serving-size, and numeric range checks).
- `domain/usecase/GetCalendarMonthUseCase.kt` — remove `gridStartDate.isAfter(gridEndDate)` early return; pass raw logs to `computeFromLogs` (span reconstruction filters once inside `PredictCyclesUseCase`).
- `data/repository/MealRepositoryImpl.kt` — remove duplicate slot `require` + `.trim()` in `logQuickAdd`/`logFoodEntry`.
- `domain/usecase/LogRecipeUseCase.kt` — remove DB-persisted ingredient macro re-validation block and `isValidMacro` (keep empty-ingredients/date/slot requires).
- `data/dao/DailyEntryDao.kt` — remove internal `require` date-match checks in `saveDailyRecord`.
- `domain/usecase/SaveDailyRecordUseCase.kt` — add lowercase to trim normalization (chip boundary, mirrors `HistoricalImportParser`).
- Tests — `CreateCustomFoodUseCaseTest` (drop length/unit tests), `DashboardViewModelTest` (drop UI-constrained blank-name/invalid-quantity VM tests), `FoodSearchViewModelTest` (drop duplicate VM validation tests), `RecipeBuilderViewModelTest` (drop saveError tests), `SettingsViewModelTest` (drop invalid-range test), `CalendarViewModelTest` (drop clamp test), `GetCalendarMonthUseCaseTest`/`PredictCyclesUseCaseTest` (adjust inverted-range expectations if present).

## Tasks & Acceptance

**Execution:**
- [x] 3.1 — Strip synchronous guards in `DashboardFragment`, `CalendarFragment`, `SettingsFragment`, `RecipeBuilderFragment`, `RecipeListFragment` and slot checks in `LogFoodQuantityDialogFragment`/`LogRecipeDialogFragment`.
- [x] 3.2 — Strip layered re-validation in `DashboardViewModel`, `MealRepositoryImpl`, `CreateCustomFoodUseCase`, `CreateCustomFoodDialogFragment`, `SettingsViewModel`, `CalendarViewModel`, `GetCalendarMonthUseCase`, `LogRecipeUseCase`, `DailyEntryDao`, `DailyEntryViewModel`; consolidate chip normalization in `SaveDailyRecordUseCase`; remove `RecipeBuilderViewModel` saveError plumbing.
- [x] Tests — Update the JVM suites listed in the Code Map so `testDebugUnitTest` passes with the removed behaviors.

**Acceptance Criteria:**
- E06-REQ-07: Synchronous `isAdded`/`_binding`/`isStateSaved` guards and 2x-4x input re-validation already enforced by XML controls or DB writers are removed; retained `withEndAction` guards and single-boundary validation unchanged.
- INV-2/INV-4: `domain/` stays Android-free; verification runs without an emulator.

## Implementation Notes

- `PreviewHistoricalImportUseCase` already contains no internal `require` checks (empty-date handling maps to `HistoricalImportError.EmptyFile`), so no change was needed there.
- Chip normalization now lowercases in `SaveDailyRecordUseCase` (symptoms dedupe via `distinct()` on lowercased tokens); `SaveDailyRecordUseCaseTest` expectation updated to lowercased values.
- `RecipeBuilderViewModel.saveRecipe` is now a void pass-through to `SaveRecipeUseCase` (fragment pre-validates name/drafts); its `saveError`/`clearSaveError` LiveData plumbing deleted.
- `SettingsViewModel.ERROR_INVALID_DATE_RANGE` deleted; `SettingsFragment.mapErrorMessage` drops the dead branch (string resource `export_error_range` left in place to avoid unrelated resource churn).
- `LogRecipeUseCaseTest` second-ingredient validate-then-write tests deleted with the DB-persisted macro re-validation block (validation lives solely in `SaveRecipeUseCase`, the sole writer).

## Plan Change Log

## Review Triage Log

## Verification

**Commands:**
- `./gradlew.bat testDebugUnitTest` — result: BUILD SUCCESSFUL (all JVM unit tests pass).
- `./gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest` — result: BUILD SUCCESSFUL (both APKs assemble cleanly).
- Net diff: 27 source/test files, +46/-444 lines.

**Manual checks (if no CLI):**
- None required beyond the standard build; on-device smoke of calendar day-tap sheet and quick-add dialog is covered by routine manual testing (no emulator per INV-4).
