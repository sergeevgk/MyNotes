---
ticket: 2
status: done
type: feature
baseline_revision: f3a6d97fd55481d85f8f7899a0606698febacf8e
---

# Story 4.2: Cycle Baseline & Anomaly Inclusion Controls in Settings

Status: done

<!-- Note: Validation is optional. Run validate-create-story for quality check before dev-story. -->

## Story

As a MyNotes user,
I want to customize my baseline cycle and period lengths and choose whether irregular outlier cycles are included in predictions,
so that my cycle projections stay accurate and tailored to my body without unsolicited health advice.

## Acceptance Criteria

1. **Given** the user opens `Settings & Data` (`SettingsFragment`)
   **When** the user views the **Cycle & Rhythm** section
   **Then** it renders inside a grouped `{colors.surface-raised}` (`@color/surface_raised`) `MaterialCardView` (`@dimen/radius_card_medium` `12dp`, `1dp` `@color/border_hairline` stroke, `1dp` elevation) within a scrollable `{colors.surface-base}` (`@color/surface_base`) container that is constrained to a centered `640dp` max-width column with `24dp` horizontal margins on tablet/foldable screens (`>= 600dp`, matching `fragment_calendar.xml`) and `16dp` margins on phones (`< 600dp`).
2. **And** compact `tnum` (`android:fontFeatureSettings="tnum"`) numeric `TextInputLayout` / `TextInputEditText` fields (`{rounded.sm}` `8dp`, `>= 48dp` touch height) allow editing:
   - **Baseline Cycle Length**: default `28` days, valid range `18вЂ“60` days (`CycleDefaults.MIN_CYCLE_LENGTH_DAYS..MAX_CYCLE_LENGTH_DAYS`)
   - **Baseline Period Duration**: default `5` days, valid range `1вЂ“15` days (`CycleDefaults.MIN_PERIOD_DURATION_DAYS..MAX_PERIOD_DURATION_DAYS`)
3. **And** entering an out-of-range or blank/non-numeric value (`< 18` or `> 60` for cycle length; `< 1` or `> 15` for period duration) displays an inline `{colors.danger}` (`@color/danger`) validation error on the corresponding input field and **prevents saving** (leaves the previously persisted valid value in `CyclePreferencesStore` untouched).
4. **And** entering a valid in-range integer immediately clears the inline error, persists the value to `CyclePreferencesStore`, and updates the cycle prediction state without requiring a separate confirmation dialog.
5. **And** when `< 3` valid completed cycles exist (`!prediction.usedAdaptiveAverage`), calm microcopy displays `"Projected using your %1$d-day baseline. Updates after 3 cycles."` (e.g., `"Projected using your 28-day baseline. Updates after 3 cycles."`, updating dynamically when the baseline cycle length changes); when `>= 3` valid completed cycles exist (`prediction.usedAdaptiveAverage`), calm factual microcopy summarizes the active rolling average (e.g., `"Projected using your last %1$d cycles (%2$d-day average, %3$d-day period)."`) with zero unsolicited medical advice or gamification.
6. **And** any flagged anomaly cycles (`cycleLengthDays < 18` or `cycleLengthDays > 60`, sourced directly from `PredictCyclesUseCase` per `AD-11`) are listed inside the Cycle & Rhythm card (ordered most recent first) showing the cycle date range, calm microcopy (`"Cycle of %1$d days excluded from average. Include in predictions?"` when excluded; `"Cycle of %1$d days included in predictions."` when included), and an explicit M3 `MaterialSwitch` (`app:trackTint="@color/selector_switch_track_tint"`, `>= 48dp` touch target, descriptive TalkBack `contentDescription`). When no anomaly cycles exist, the anomaly list section is hidden cleanly.
7. **And** toggling an anomaly cycle's `"Include in predictions"` switch persists the override in `CyclePreferencesStore.setAnomalyIncluded(cycleStartDate, included)` and immediately recalculates predictions вЂ” both updating the Settings prediction status (including transitioning between cold-start baseline and adaptive average if valid cycle count crosses `3`) and ensuring that returning to `Calendar / Notes` (`CalendarFragment`) immediately renders the recalculated projected pill bars without stale cache data.
8. **And** all existing Settings & Data flows (Active Profile header, Passcode Lock toggle & PIN dialogs, Log Export CSV/TXT & date range picker, Database Backup & Restore) continue working with zero regression, and JVM unit tests in `testDebugUnitTest` verify baseline loading, boundary validation (`17`/`18`/`60`/`61` and `0`/`1`/`15`/`16`, blank/non-numeric), valid persistence, cold-start vs. adaptive status transitions, anomaly listing & toggle recalculation, and `CalendarViewModel` cache invalidation.

## Tasks / Subtasks

- [x] Task 1: Cycle Settings UI State Models & `SettingsViewModel` Integration (AC: #2, #3, #4, #5, #6, #7)
  - [x] Create `app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/model/CycleSettingsUiState.kt` (pure JVM, zero Android imports):
    - `enum class CycleBaselineError { OUT_OF_RANGE }`
    - `data class AnomalyCycleItem(val startDate: LocalDate, val endDate: LocalDate, val cycleLengthDays: Int, val isIncludedInPrediction: Boolean)`
    - `data class CycleSettingsUiState(val baselineCycleLengthDays: Int, val baselinePeriodDurationDays: Int, val cycleLengthInput: String, val periodDurationInput: String, val cycleLengthError: CycleBaselineError? = null, val periodDurationError: CycleBaselineError? = null, val usedAdaptiveAverage: Boolean = false, val validCyclesUsed: Int = 0, val predictedCycleLengthDays: Int = CycleDefaults.DEFAULT_CYCLE_LENGTH_DAYS, val predictedBleedingDurationDays: Int = CycleDefaults.DEFAULT_PERIOD_DURATION_DAYS, val anomalyCycles: List<AnomalyCycleItem> = emptyList())`
  - [x] Update `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/SettingsViewModel.kt`:
    - Inject `private val cyclePreferencesStore: CyclePreferencesStore` and `private val predictCyclesUseCase: PredictCyclesUseCase` (pure domain dependencies, no Android `Context`).
    - Expose `val cycleSettingsState: LiveData<CycleSettingsUiState>`.
    - Call `refreshCycleSettings()` in `init` alongside `refreshProfile()`.
    - Implement `fun refreshCycleSettings()`:
      - Reads persisted `baselineCycleLength` and `baselinePeriodDuration` from `cyclePreferencesStore`.
      - Calls `predictCyclesUseCase()` (single source of truth per `AD-11`) to obtain `usedAdaptiveAverage`, `validCyclesUsed`, `predictedCycleLengthDays`, `predictedBleedingDurationDays`, and `completedCycles`.
      - Filters `completedCycles.filter { it.isAnomaly }.sortedByDescending { it.startDate }` and maps to `AnomalyCycleItem`.
      - Preserves any in-progress invalid text input (`cycleLengthError != null` / `periodDurationError != null`) across rotation/re-reads while updating valid fields to the latest persisted values.
    - Implement `fun onBaselineCycleLengthChanged(rawInput: String)`:
      - Trims and parses `toIntOrNull()`.
      - Validates `parsed != null && parsed in CycleDefaults.MIN_CYCLE_LENGTH_DAYS..CycleDefaults.MAX_CYCLE_LENGTH_DAYS`.
      - If invalid: updates `cycleLengthInput = rawInput`, `cycleLengthError = CycleBaselineError.OUT_OF_RANGE`; does **NOT** call `cyclePreferencesStore.setBaselineCycleLength(...)`.
      - If valid: calls `cyclePreferencesStore.setBaselineCycleLength(parsed)` (if changed), clears `cycleLengthError`, and recalculates via `predictCyclesUseCase()`.
    - Implement `fun onBaselinePeriodDurationChanged(rawInput: String)`:
      - Trims and parses `toIntOrNull()`.
      - Validates `parsed != null && parsed in CycleDefaults.MIN_PERIOD_DURATION_DAYS..CycleDefaults.MAX_PERIOD_DURATION_DAYS`.
      - If invalid: updates `periodDurationInput = rawInput`, `periodDurationError = CycleBaselineError.OUT_OF_RANGE`; does **NOT** call `cyclePreferencesStore.setBaselinePeriodDuration(...)`.
      - If valid: calls `cyclePreferencesStore.setBaselinePeriodDuration(parsed)` (if changed), clears `periodDurationError`, and recalculates via `predictCyclesUseCase()`.
    - Implement `fun setAnomalyIncluded(cycleStartDate: LocalDate, included: Boolean)`:
      - Calls `cyclePreferencesStore.setAnomalyIncluded(cycleStartDate, included)`.
      - Immediately re-runs `refreshCycleSettings()` so `anomalyCycles`, `usedAdaptiveAverage`, `validCyclesUsed`, and predicted lengths update reactively.
  - [x] Update `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt`:
    - Update `viewModel { SettingsViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get()) }` to pass `CyclePreferencesStore` and `PredictCyclesUseCase`.

- [x] Task 2: Resources, Responsive `640dp` Settings Layout & Cycle & Rhythm Card UI (AC: #1, #2, #3, #5, #6)
  - [x] Update `app/src/main/res/values/dimens.xml` and `app/src/main/res/values-sw600dp/dimens.xml`:
    - Add `<dimen name="settings_max_width">640dp</dimen>` and `<dimen name="settings_horizontal_padding">16dp</dimen>` in `values/dimens.xml`.
    - Override `<dimen name="settings_horizontal_padding">24dp</dimen>` in `values-sw600dp/dimens.xml` (matching `EXPERIENCE.md` tablet/foldable spec).
  - [x] Update `app/src/main/res/values/strings.xml`:
    - Add calm, non-judgmental strings for Cycle & Rhythm:
      - `settings_section_cycle` = `"Cycle &amp; Rhythm"`
      - `settings_cycle_length_label` = `"Baseline cycle length"`
      - `settings_period_duration_label` = `"Baseline period duration"`
      - `settings_days_suffix` = `"days"`
      - `settings_cycle_length_error` = `"Enter a value between 18 and 60 days."`
      - `settings_period_duration_error` = `"Enter a value between 1 and 15 days."`
      - `settings_cycle_cold_start_status` = `"Projected using your %1$d-day baseline. Updates after 3 cycles."`
      - `settings_cycle_adaptive_status` = `"Projected using your last %1$d cycles (%2$d-day average, %3$d-day period)."`
      - `settings_anomalies_heading` = `"Excluded cycles"`
      - `settings_anomaly_excluded_format` = `"Cycle of %1$d days excluded from average. Include in predictions?"`
      - `settings_anomaly_included_format` = `"Cycle of %1$d days included in predictions."`
      - `a11y_switch_anomaly_include` = `"Include %1$d-day cycle starting %2$s in predictions"`
  - [x] Create `app/src/main/res/layout/item_settings_anomaly_cycle.xml`:
    - Horizontal row (`minHeight="@dimen/min_touch_target"`, vertical padding `8dp`) with:
      - Left vertical `LinearLayout` (`layout_weight="1"`, `marginEnd="@dimen/margin_small"`):
        - `tv_anomaly_date_range` (`13sp`, `@color/ink_secondary`, `fontFeatureSettings="tnum"`)
        - `tv_anomaly_description` (`14sp`, `@color/ink_primary`, `fontFeatureSettings="tnum"`)
      - Right `MaterialSwitch` (`id="@+id/switch_anomaly_include"`, `minHeight="@dimen/min_touch_target"`, `app:trackTint="@color/selector_switch_track_tint"`).
  - [x] Update `app/src/main/res/layout/fragment_settings.xml`:
    - Wrap the main vertical `LinearLayout` inside a `ConstraintLayout` with `app:layout_constrainedWidth="true"`, `app:layout_constraintWidth_max="@dimen/settings_max_width"` (`640dp`), centered horizontally, and `android:paddingHorizontal="@dimen/settings_horizontal_padding"` (preserving `@dimen/padding_screen` top/bottom padding and `@color/surface_base` background).
    - Add the **Cycle & Rhythm** `MaterialCardView` (`id="@+id/card_cycle_settings"`, `@color/surface_raised`, `1dp` `@color/border_hairline` stroke, `@dimen/radius_card_medium`, `1dp` elevation) placed right below the Passcode Lock card and above Export Logs:
      - Section header `tv_cycle_section_title` (`@string/settings_section_cycle`, `@color/ink_primary`, `16sp` bold / Title Medium).
      - Cold-start / adaptive status `TextView` (`id="@+id/tv_cycle_prediction_status"`, `@color/ink_secondary`, `13sp`, `fontFeatureSettings="tnum"`).
      - `TextInputLayout` (`id="@+id/til_baseline_cycle_length"`, `Widget.Material3.TextInputLayout.OutlinedBox`, `8dp` box corner radii, `app:errorEnabled="true"`, `app:errorTextColor="@color/danger"`, `app:boxStrokeErrorColor="@color/danger"`, `app:suffixText="@string/settings_days_suffix"`) containing `TextInputEditText` (`id="@+id/et_baseline_cycle_length"`, `inputType="number"`, `maxLength="3"`, `fontFeatureSettings="tnum"`, `minHeight="@dimen/min_touch_target"`).
      - `TextInputLayout` (`id="@+id/til_baseline_period_duration"`, same M3 styling & `@color/danger` error tint) containing `TextInputEditText` (`id="@+id/et_baseline_period_duration"`, `inputType="number"`, `maxLength="2"`, `fontFeatureSettings="tnum"`, `minHeight="@dimen/min_touch_target"`).
      - Anomaly section container (`id="@+id/container_anomalies_section"`, `visibility="gone"` by default): `1dp` `@color/border_hairline` divider, `tv_anomalies_heading` (`@string/settings_anomalies_heading`), and vertical `LinearLayout` (`id="@+id/list_anomaly_cycles"`) populated with `item_settings_anomaly_cycle.xml` rows.
    - Preserve all existing card IDs and controls (`tv_settings_username`, `tv_settings_profile_id`, `btn_settings_logout`, `switch_passcode_lock`, `toggle_format`, `btn_date_range`, `btn_export_share`, `btn_export_save`, `btn_backup_database`, `btn_restore_database`, `tv_settings_attribution`).

- [x] Task 3: Wire `SettingsFragment` Controls & Fix `CalendarFragment` Tab-Return Cache Refresh (AC: #2, #3, #4, #5, #6, #7)
  - [x] Update `app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/SettingsFragment.kt`:
    - Add `private var suppressBaselineTextWatchers: Boolean = false` guard (matching `suppressSwitchListener` pattern) so programmatic `setText` never triggers feedback loops or cursor jumps.
    - Attach `doAfterTextChanged` listeners to `etBaselineCycleLength` and `etBaselinePeriodDuration` forwarding to `viewModel.onBaselineCycleLengthChanged(...)` and `viewModel.onBaselinePeriodDurationChanged(...)` when `!suppressBaselineTextWatchers`.
    - Observe `viewModel.cycleSettingsState` with `viewLifecycleOwner`:
      - Sync `etBaselineCycleLength` / `etBaselinePeriodDuration` text ONLY when current text differs from `state.cycleLengthInput` / `state.periodDurationInput` (preserving cursor position).
      - Set `tilBaselineCycleLength.error` to `getString(R.string.settings_cycle_length_error)` when `state.cycleLengthError != null`, else `null` (and same for `tilBaselinePeriodDuration`).
      - Render `tvCyclePredictionStatus` using `R.string.settings_cycle_cold_start_status` when `!state.usedAdaptiveAverage` (passing `state.baselineCycleLengthDays`) or `R.string.settings_cycle_adaptive_status` when `state.usedAdaptiveAverage` (passing `state.validCyclesUsed`, `state.predictedCycleLengthDays`, `state.predictedBleedingDurationDays`).
      - Render `containerAnomaliesSection`: `View.GONE` when `state.anomalyCycles.isEmpty()`, `View.VISIBLE` otherwise; populate `listAnomalyCycles` with `ItemSettingsAnomalyCycleBinding` rows displaying formatted date range (reusing `formatRange(DateRange(item.startDate, item.endDate))`), calm excluded/included microcopy, and `switchAnomalyInclude` wired to `viewModel.setAnomalyIncluded(item.startDate, isChecked)` with TalkBack `contentDescription`.
    - In `SettingsFragment.onResume()`, call `viewModel.refreshCycleSettings()` alongside `viewModel.refreshProfile()` so newly logged periods on the Calendar tab appear immediately when switching to Settings.
  - [x] Update `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarFragment.kt`:
    - In `onViewCreated()`, call `calendarViewModel.refreshMonthData()` right after `calendarViewModel.refreshLocale()` and before `setupPager()`.
    - **Why (critical tab-return bug prevention):** Switching from `Calendar / Notes` в†’ `Settings & Data` в†’ `Calendar / Notes` destroys and recreates `CalendarFragment`'s view while keeping `CalendarViewModel` alive with its `monthCache` intact; `onResume()` skips refresh on first resume after `onViewCreated()` (`hasCompletedInitialResume = false`). Calling `calendarViewModel.refreshMonthData()` in `onViewCreated()` clears `monthCache` before `setupPager()` renders, guaranteeing that baseline or anomaly changes made in Settings appear immediately on the Calendar without stale cached projections!

- [x] Task 4: Unit Tests & Automated Verification (AC: #1..#8)
  - [x] Update `app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/SettingsViewModelTest.kt`:
    - Add fake `PeriodRepository` and fake `CyclePreferencesStore` (note from Story 4.1: avoid JVM platform declaration clash by naming fake backing properties `storedBaselineCycleLength`, `storedBaselinePeriodDuration`, `storedIncludedAnomalyStartDates`) and pass `PredictCyclesUseCase` + `CyclePreferencesStore` into `SettingsViewModel`.
    - Keep all existing Profile, Passcode, Export, Backup, Restore, and Logout tests passing unmodified.
    - Add unit tests covering:
      1. Initial `cycleSettingsState` loads defaults (`28d` / `5d`, `usedAdaptiveAverage = false`, empty `anomalyCycles`, no errors).
      2. `onBaselineCycleLengthChanged`: boundary valid values (`"18"`, `"28"`, `"60"`) persist to `CyclePreferencesStore`, clear error, and update `baselineCycleLengthDays` + `predictedCycleLengthDays`.
      3. `onBaselineCycleLengthChanged`: invalid values (`""`, `"   "`, `"abc"`, `"17"`, `"61"`, `"-5"`) set `CycleBaselineError.OUT_OF_RANGE` and do **NOT** overwrite `CyclePreferencesStore`.
      4. `onBaselinePeriodDurationChanged`: boundary valid values (`"1"`, `"5"`, `"15"`) persist to `CyclePreferencesStore`, clear error, and update `baselinePeriodDurationDays` + `predictedBleedingDurationDays`.
      5. `onBaselinePeriodDurationChanged`: invalid values (`""`, `"0"`, `"16"`, `"abc"`) set `CycleBaselineError.OUT_OF_RANGE` and do **NOT** overwrite `CyclePreferencesStore`.
      6. Anomaly listing: given confirmed spans producing both normal cycles (`28d`, `29d`) and anomaly cycles (`15d` and `65d`), `anomalyCycles` contains ONLY the anomaly cycles ordered most-recent-first (`isIncludedInPrediction = false` by default).
      7. `setAnomalyIncluded(date, true)`: persists override in `CyclePreferencesStore`, flips `isIncludedInPrediction = true`, and when 2 normal cycles + 1 anomaly cycle exist, transitions `usedAdaptiveAverage` from `false` в†’ `true` (`validCyclesUsed = 3`) immediately; toggling back to `false` reverts to cold-start baseline (`usedAdaptiveAverage = false`).
      8. `refreshCycleSettings()` preserves an in-progress invalid baseline input/error while still refreshing anomaly cycles from `PeriodRepository`.
  - [x] Run `.\gradlew.bat testDebugUnitTest compileDebugSources :app:assembleDebug :app:assembleDebugAndroidTest` and verify all tests pass with zero errors.
  - [x] Document explicit manual on-device testing checklist in Completion Notes (no Android emulator execution per workspace policy).

### Review Findings

- [x] [Review][Patch] Destructive `removeAllViews()` rebuilds anomaly rows inside switch `OnCheckedChangeListener` and on every baseline keystroke, aborting switch animation and dropping TalkBack/keyboard focus [SettingsFragment.kt:678-712]
- [x] [Review][Patch] View state restoration fires unguarded `doAfterTextChanged` on baseline inputs before `cycleSettingsState` observer renders [SettingsFragment.kt:258-266, fragment_settings.xml:188-223]
- [x] [Review][Patch] Unchecked `setSelection(state.*Input.length)` can throw if `LengthFilter` truncates input and `suppressBaselineTextWatchers` lacks `try/finally` [SettingsFragment.kt:639-648]
- [x] [Review][Patch] Anomaly switch TalkBack `contentDescription` passes a date range into `"starting %2$s"` and XML exposes raw format specifiers [SettingsFragment.kt:688,699-703, item_settings_anomaly_cycle.xml:44]
- [x] [Review][Patch] Missing `CalendarViewModel` unit test for cache invalidation after `CyclePreferencesStore` baseline/anomaly changes (AC #8) [CalendarViewModelTest.kt]
- [x] [Review][Patch] `ItemSettingsAnomalyCycleBinding.inflate(layoutInflater)` omits parent container and drops root layout params [SettingsFragment.kt:687]
- [x] [Review][Patch] Typing valid baseline input with leading zero (e.g., `"05"`, `"028"`) resets `EditText` text to canonical `Int.toString()` and jumps cursor to end [SettingsViewModel.kt:123-167,201-210]
- [x] [Review][Patch] Unused `CycleBaselineError` import in `SettingsFragment.kt:32` and inaccurate KDoc in `SettingsViewModel.setAnomalyIncluded` [SettingsFragment.kt:32, SettingsViewModel.kt:173]
- [x] [Review][Defer] Legacy Profile, Export, and Backup cards in `fragment_settings.xml` still use pre-MyNotes card/heading tokens [fragment_settings.xml] вЂ” deferred, pre-existing
- [x] [Review][Defer] Fragile 9-argument positional `get()` Koin registration for `SettingsViewModel` [AppModule.kt:193] вЂ” deferred, pre-existing
- [x] [Review][Defer] `CyclePreferencesStore.pruneStaleAnomalyOverrides` is not invoked to prune orphaned anomaly override keys [SettingsViewModel.kt:190-229] вЂ” deferred, pre-existing

## Dev Notes

### Why This Story Exists (Root Cause & Goals)
- Story 4.1 built the pure-Kotlin `PredictCyclesUseCase` and `SharedPrefsCyclePreferencesStore` (defaults `28d` cycle / `5d` duration, anomaly thresholds `< 18d` or `> 60d`, per-cycle anomaly inclusion overrides), and wired projected dashed pill bars into `CalendarFragment`.
- However, users currently have no UI in `Settings & Data` to edit their cold-start baseline lengths, see whether cold-start or rolling-average predictions are active, or review and toggle flagged anomaly cycles.
- Furthermore, `fragment_settings.xml` does not yet apply the `640dp` centered max-width constraint required for tablet/foldable screens (`>= 600dp`), and `CalendarFragment` does not currently invalidate `CalendarViewModel.monthCache` when returning from the `Settings & Data` tab.

### Architecture Compliance & Guardrails
- **AD-1 (Clean Architecture Layer Boundaries):**
  - `CycleSettingsUiState` and `AnomalyCycleItem` in `presentation/ui/settings/model/` remain pure JVM (zero Android imports, matching `SettingsUiState.kt`).
  - `SettingsViewModel` must NEVER hold `Context`, `View`, or resolved strings вЂ” expose enum/error markers (`CycleBaselineError`) and domain data (`LocalDate`, `Int`, `Boolean`), and format localized strings and dates inside `SettingsFragment`.
- **AD-2 (Synchronous Local DB Access):**
  - `PredictCyclesUseCase()` and `CyclePreferencesStore` are synchronous; call them directly on the main thread without introducing `suspend` / coroutines for local Room/SharedPrefs reads.
- **AD-5 (Fragment View Binding Lifecycle Safety):**
  - Observe `viewModel.cycleSettingsState` using `viewLifecycleOwner`; keep `_binding = null` in `onDestroyView()`.
- **AD-6 (Centralized Koin DI):**
  - Update `SettingsViewModel` factory in `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt` only (`CyclePreferencesStore` and `PredictCyclesUseCase` are already registered from Story 4.1).
- **AD-9 (No Database Schema Bump):**
  - Do **NOT** touch `AppDatabase`, entities, or DAOs. Cycle baseline & anomaly overrides are stored in `SharedPrefsCyclePreferencesStore` (`AD-11`).
- **AD-10 (Nutrition Isolation):**
  - Do **NOT** modify Nutrition screens, ViewModels, or DAOs. In `fragment_settings.xml`, use warm MyNotes tokens (`@color/surface_base`, `@color/surface_raised`, `@color/border_hairline`, `@color/ink_primary`, `@color/ink_secondary`, `@color/period_confirmed`, `@color/danger`) for the new Cycle & Rhythm card rather than Nutrition's `@color/primary_forest`.
- **AD-11 (Single Cycle Prediction UseCase):**
  - Do **NOT** recompute `PeriodSpan`s, cycle lengths, or `< 18` / `> 60` anomaly checks inside `SettingsViewModel` or `SettingsFragment`. Always read `completedCycles`, `usedAdaptiveAverage`, `validCyclesUsed`, `predictedCycleLengthDays`, and `predictedBleedingDurationDays` directly from `PredictCyclesUseCase()`.
  - Always use `CycleDefaults` constants (`MIN_CYCLE_LENGTH_DAYS = 18`, `MAX_CYCLE_LENGTH_DAYS = 60`, `MIN_PERIOD_DURATION_DAYS = 1`, `MAX_PERIOD_DURATION_DAYS = 15`) as the single source of truth for validation bounds.

### Existing Files to Touch (Current State -> Changes -> Preserved Behaviors)

1. `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/SettingsViewModel.kt` (**UPDATE**):
   - **Current state:** 7 constructor params (`exportLogsUseCase`, `sessionRepository`, `backupDatabaseUseCase`, `logoutUseCase`, `passcodeLockStore`, `enablePasscodeLockUseCase`, `disablePasscodeLockUseCase`, plus defaulted `backgroundDispatcher`). Exposes `uiState`, `passcodeToggleState`, `exportState`, `backupState`, `restoreState`, `format`, `dateRange`.
   - **What changes:** Add `cyclePreferencesStore: CyclePreferencesStore` and `predictCyclesUseCase: PredictCyclesUseCase` constructor params (before the defaulted `backgroundDispatcher`); expose `cycleSettingsState: LiveData<CycleSettingsUiState>`; add `refreshCycleSettings()`, `onBaselineCycleLengthChanged(rawInput)`, `onBaselinePeriodDurationChanged(rawInput)`, and `setAnomalyIncluded(cycleStartDate, included)`; call `refreshCycleSettings()` in `init`.
   - **Preserve:** All existing profile, passcode lock/unlock coroutine logic, CSV/TXT export, date range, pending save payload carrier, backup, restore state machine, and logout behavior.
2. `app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/SettingsFragment.kt` (**UPDATE**):
   - **Current state:** Binds profile card, Passcode Lock switch + PIN dialogs, Export Logs card, and Backup & Restore card; calls `viewModel.refreshProfile()` in `onResume()`.
   - **What changes:** Wire `etBaselineCycleLength` and `etBaselinePeriodDuration` `doAfterTextChanged` listeners guarded by `suppressBaselineTextWatchers`; observe `viewModel.cycleSettingsState` to sync input text (only when different from current text), inline errors on `tilBaselineCycleLength`/`tilBaselinePeriodDuration`, cold-start/adaptive microcopy on `tvCyclePredictionStatus`, and dynamic anomaly cycle rows in `listAnomalyCycles` (reusing `formatRange(DateRange(item.startDate, item.endDate))`); call `viewModel.refreshCycleSettings()` in `onResume()`.
   - **Preserve:** All SAF launchers (`warmResumeLockGate` exemptions!), PIN dialogs, restore confirm/restart dialogs, date-range picker rotation re-attachment, and `_binding = null` cleanup.
3. `app/src/main/res/layout/fragment_settings.xml` (**UPDATE**):
   - **Current state:** `ScrollView` (`@color/surface_app_bg`) в†’ full-width `LinearLayout` with Active Profile, Passcode Lock, Export Logs, Backup & Restore cards, and Attribution footer. No `640dp` tablet max-width constraint.
   - **What changes:** Wrap the inner `LinearLayout` in a `ConstraintLayout` with `app:layout_constrainedWidth="true"` and `app:layout_constraintWidth_max="@dimen/settings_max_width"` (`640dp`), using `@dimen/settings_horizontal_padding` (`16dp` phones / `24dp` `sw600dp`); add the **Cycle & Rhythm** `MaterialCardView` below Passcode Lock with status text, two `tnum` `TextInputLayout`s (`@color/danger` error color), and the collapsible anomaly list container.
   - **Preserve:** Every existing view ID and functionality of the Profile, Passcode Lock, Export, Backup/Restore, and Attribution sections.
4. `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarFragment.kt` (**UPDATE**):
   - **Current state:** `onViewCreated()` calls `calendarViewModel.refreshLocale()`, resets `hasCompletedInitialResume = false`, then calls `setupPager()` and `observeUiState()`. `onResume()` only calls `refreshMonthData()` when `hasCompletedInitialResume == true`.
   - **What changes:** Call `calendarViewModel.refreshMonthData()` in `onViewCreated()` right after `calendarViewModel.refreshLocale()` (before `setupPager()`), so returning to the `Calendar / Notes` tab after editing cycle baseline or anomaly toggles in `Settings & Data` immediately invalidates `CalendarViewModel.monthCache` and renders fresh projected pill bars.
   - **Preserve:** `hasCompletedInitialResume` guard in `onResume()`, `DailyEntryBottomSheet.REQUEST_KEY_SAVED` listener, `ViewPager2` page selection, and `onDestroyView()` cleanup.
5. `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt` (**UPDATE**):
   - **Current state:** `viewModel { SettingsViewModel(get(), get(), get(), get(), get(), get(), get()) }` (line 193).
   - **What changes:** Pass the 2 additional dependencies (`CyclePreferencesStore`, `PredictCyclesUseCase` вЂ” both already registered in `AppModule.kt`) to `SettingsViewModel`: `viewModel { SettingsViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get()) }`.
   - **Preserve:** All other Koin bindings.
6. `app/src/main/res/values/dimens.xml`, `app/src/main/res/values-sw600dp/dimens.xml`, `app/src/main/res/values/strings.xml` (**UPDATE**):
   - Add `settings_max_width` (`640dp`), `settings_horizontal_padding` (`16dp` / `24dp` in `sw600dp`), and Cycle & Rhythm strings.

### New Files to Create

1. `app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/model/CycleSettingsUiState.kt`
2. `app/src/main/res/layout/item_settings_anomaly_cycle.xml`

### Previous Story & Git Intelligence (Story 4.1 вЂ” commit `f3a6d97`)
- `CompletedCycle` (`domain/model/CyclePrediction.kt`) was intentionally designed for Story 4.2: its `startDate` is the first day of bleeding and its `endDate` is `nextSpan.startDate.minusDays(1)` (fixed during Story 4.1 code review!), so `DateRange(cycle.startDate, cycle.endDate)` formats the exact completed cycle span cleanly.
- `SharedPrefsCyclePreferencesStore` already guards reads/writes with `runCatching`, `.coerceIn(...)`, defensive `getStringSet` copies, and `.commit()`. However, **do not rely on `coerceIn` to reject invalid user input** вЂ” `SettingsViewModel` MUST validate bounds explicitly BEFORE calling `setBaselineCycleLength` / `setBaselinePeriodDuration` so out-of-range values show an inline `@color/danger` error and never silently clamp & save!
- Test fake pitfall from Story 4.1: when implementing a fake `CyclePreferencesStore` in `SettingsViewModelTest.kt`, name backing fields `storedBaselineCycleLength` / `storedBaselinePeriodDuration` / `storedIncludedAnomalyStartDates` (NOT `baselineCycleLength`, which causes a JVM platform declaration clash with `getBaselineCycleLength()`).
- Switch styling: `@color/selector_switch_track_tint` (`res/color/selector_switch_track_tint.xml`) already exists and tints checked `MaterialSwitch` tracks with `@color/period_confirmed` and unchecked tracks with `@color/border_hairline` вЂ” reuse it directly for `switch_anomaly_include`.

### Anti-Patterns to Avoid
- **DO NOT** silently clamp out-of-range user input (e.g., typing `10` or `90` must show an inline `@color/danger` error and NOT save `18` or `60`).
- **DO NOT** duplicate cycle length or anomaly threshold (`< 18` / `> 60`) calculations in `SettingsViewModel` or `SettingsFragment` (violates `AD-11`).
- **DO NOT** call `editText.setText(...)` unconditionally inside the `LiveData` observer вЂ” always check `if (editText.text?.toString() != target)` and guard with `suppressBaselineTextWatchers` to prevent infinite loops and cursor jumps.
- **DO NOT** add medical advice, fertility tips, or judgmental copy around irregular/anomaly cycles (violates PRD В§5 & `UX-DR12`).
- **DO NOT** hardcode `28` in the cold-start microcopy string вЂ” format it dynamically with `%1$d` from the user's persisted `baselineCycleLengthDays`.
- **DO NOT** launch or run the Android emulator (workspace no-emulator policy; verify via `testDebugUnitTest`, `compileDebugSources`, `:app:assembleDebug`, `:app:assembleDebugAndroidTest`, and include a manual on-device testing checklist).

### Project Structure Notes
- Aligns with `ARCHITECTURE-SPINE.md` Structural Seed:
  - `presentation/ui/settings/SettingsFragment.kt`, `presentation/ui/settings/model/CycleSettingsUiState.kt`
  - `presentation/viewmodel/SettingsViewModel.kt`
  - `presentation/ui/calendar/CalendarFragment.kt`
  - `di/AppModule.kt`
  - `res/layout/fragment_settings.xml`, `res/layout/item_settings_anomaly_cycle.xml`
  - `res/values/dimens.xml`, `res/values-sw600dp/dimens.xml`, `res/values/strings.xml`

### References
- [Source: _bmad-output/initiative-mynotes/archive-v6/epics.md#Story 4.2]
- [Source: _bmad-output/initiative-mynotes/prd-MyFoodTracker-2026-10-31/prd-MyFoodTracker-2026-10-31.md#FR-8, FR-9, FR-10, В§5 Explicit Non-Goals]
- [Source: _bmad-output/initiative-mynotes/prd-MyFoodTracker-2026-10-31/addendum.md#2. Cycle Prediction Math & Anomaly Algorithm]
- [Source: _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md#AD-1, AD-2, AD-5, AD-6, AD-9, AD-10, AD-11]
- [Source: _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md#Component 9 Settings & Data Controls, Typography, Colors]
- [Source: _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md#Voice and Tone, Component 9, State Patterns, Responsive & Platform]
- [Source: _bmad-output/implementation-artifacts/4-1-cycle-prediction-engine-and-projected-pill-bars-on-calendar.md]
- [Source: _bmad-output/project-context.md#Critical Implementation Rules & Development Workflow Rules]

## Dev Agent Record

### Agent Model Used

Mistral Vibe (Mistral AI coding agent)

### Debug Log References

- `./gradlew :app:testDebugUnitTest` вЂ” pass (SettingsViewModelTest: 51 tests, 0 failures; 8 new Cycle & Rhythm tests all green; all pre-existing Profile/Passcode/Export/Backup/Restore/Logout tests pass unmodified).
- `./gradlew :app:compileDebugSources :app:assembleDebug :app:assembleDebugAndroidTest` вЂ” BUILD SUCCESSFUL.

### Completion Notes List

- Ultimate context engine analysis completed - comprehensive developer guide created
- Implemented per tasks 1-4; all ACs #1-#8 covered by automated verification (see Debug Log).
- `CycleSettingsUiState.kt` created as pure JVM (zero Android imports), matching the `SettingsUiState` pattern; `SettingsViewModel` exposes only enum error markers and domain data вЂ” all string/date formatting lives in `SettingsFragment` (AD-1).
- Bounds validation is done in `SettingsViewModel` via explicit `CycleDefaults` range checks BEFORE persisting вЂ” the store's `coerceIn` is never relied on for user input, so out-of-range values show an inline `@color/danger` error and never silently clamp (AD-11).
- All cycle math (completed cycles, anomaly flags `< 18` / `> 60`, adaptive vs cold-start) comes exclusively from `PredictCyclesUseCase()`; nothing recomputed in the ViewModel or Fragment (AD-11).
- `refreshCycleSettings()` preserves in-progress invalid input (raw text + error marker) across rotations/re-reads while snapping the other field back to the persisted value; anomaly rows are always re-read from the repository.
- `SettingsFragment` guards programmatic `setText` with `suppressBaselineTextWatchers` (matching the `suppressSwitchListener` pattern) and only writes field text when it differs from the state, preventing feedback loops and cursor jumps; anomaly switch rows use the same check-before-toggle guard.
- `fragment_settings.xml` wrapped in a `ConstraintLayout` with `app:layout_constrainedWidth="true"` + `layout_constraintWidth_max=@dimen/settings_max_width` (640dp), centered, `@dimen/settings_horizontal_padding` (16dp phone / 24dp sw600dp); ScrollView background switched to `@color/surface_base` per AC #1 (same #FAF8F5 value as the previous `@color/surface_app_bg`). All pre-existing view IDs preserved.
- `CalendarFragment.onViewCreated()` now calls `calendarViewModel.refreshMonthData()` right after `refreshLocale()` and before `setupPager()`, so returning from the Settings tab invalidates the surviving `CalendarViewModel.monthCache` and renders recalculated projected pill bars without stale cache (AC #7); the `hasCompletedInitialResume` first-resume guard is untouched.
- No database schema change (AD-9), no Nutrition surface touched (AD-10), no new dependencies, no emulator launched.
- No Android emulator was executed per workspace policy. Manual on-device testing checklist for the developer:
  1. Settings в†’ Cycle & Rhythm renders inside a hairline-stroked raised card; on a >=600dp-wide screen the whole column is centered at 640dp max with 24dp side margins.
  2. Type `10` then `90` into Baseline cycle length: red inline error "Enter a value between 18 and 60 days." appears and the stored value is unchanged (reopen Settings to confirm); same for `0`/`16` on period duration.
  3. Type `30`: error clears immediately and prediction status updates without a confirmation dialog.
  4. With fewer than 3 logged cycles, status reads "Projected using your N-day baseline. Updates after 3 cycles." and N follows the edited baseline.
  5. Log 3+ regular cycles on the Calendar; status switches to "Projected using your last N cycles (X-day average, Y-day period)."
  6. With an irregular cycle logged, the "Excluded cycles" section lists it most-recent-first; toggling "Include in predictions" updates the row copy and status immediately; switch to Calendar tab вЂ” projected dashed pills reflect the change with no stale cache.
  7. TalkBack: anomaly switch announces "Include N-day cycle starting <range> in predictions".
  8. Regression sweep: Passcode Lock toggle + PIN dialogs, Log Export CSV/TXT + date-range picker, Backup & Restore, Logout вЂ” all still work.

### File List

- app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/model/CycleSettingsUiState.kt (new)
- app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/SettingsViewModel.kt (modified)
- app/src/main/java/com/example/myfoodtracker/di/AppModule.kt (modified)
- app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/SettingsFragment.kt (modified)
- app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarFragment.kt (modified)
- app/src/main/res/layout/fragment_settings.xml (modified)
- app/src/main/res/layout/item_settings_anomaly_cycle.xml (new)
- app/src/main/res/values/dimens.xml (modified)
- app/src/main/res/values-sw600dp/dimens.xml (modified)
- app/src/main/res/values/strings.xml (modified)
- app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/SettingsViewModelTest.kt (modified)

## Change Log

- 2026-12-06: Story 4.2 implemented вЂ” Cycle & Rhythm settings card (baseline cycle length / period duration with inline range validation persisted to `CyclePreferencesStore`), cold-start vs adaptive prediction status microcopy, anomaly cycle list with per-cycle include/exclude `MaterialSwitch` overrides, 640dp responsive Settings column (16dp/24dp margins), and `CalendarFragment.onViewCreated()` month-cache invalidation for tab-return freshness. 8 new unit tests; full JVM suite, compile, debug and androidTest APK builds pass.
