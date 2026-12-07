---
ticket: 3
status: done
type: feature
baseline_revision: b212efd4f90c32c01e204c5d5aa5f512df7fd2fb
---
# Story 3.3: Unified Daily Entry Sheet (Period Flow, Check-in Chips & Freeform Journal)

Status: done

<!-- Note: Validation is optional. Run validate-create-story for quality check before dev-story. -->

## Story

As a MyNotes user,
I want to tap any calendar date to open a single daily sheet where I can toggle my period flow, tap quick check-in chips, and write a freeform note,
so that I can complete a daily check-in in under 15 seconds with automatic local saving.

## Acceptance Criteria

1. **Given** the user is on `Calendar / Notes` (`CalendarFragment`)
   **When** the user taps any date cell (including leading/trailing dates visible in the 7-column grid)
   **Then** `DailyEntryBottomSheet` opens within `<= 100ms` with `{rounded.lg}` (`16dp`) top corners, `{colors.surface-raised}` (`#FFFFFF` light / `#211E1B` dark) surface, max height `85vh`, centered `560dp` max-width on `>= 600dp` tablet/foldable screens, skipping sheet slide and tier reveal animations when system Reduce Motion (`ANIMATOR_DURATION_SCALE == 0f`) is enabled, populated with the actual existing `PeriodLog` and `DailyEntry` records for that date, and displaying the locale-formatted date header (e.g., `"Tuesday, Nov 3, 2026"`) + `Done` action (`@color/period_confirmed`).
2. **And** Tier 1 provides an instant *"Period active today"* switch (`>= 48dp` touch target); toggling ON applies the soft rose active surface tint (`@color/period_predicted`) and reveals a 4-state `{rounded.sm}` (`8dp`) flow selector (`Spotting`, `Light`, `Medium` [default], `Heavy`, each `>= 48dp` touch height without clipping up to 200% font scale), and toggling OFF hides the flow selector and removes the `PeriodLog` row for that date upon commit.
3. **And** Tier 2 provides single-tap `>= 48dp` toggleable `{rounded.sm}` (`8dp`) filter chips for:
   - **Mood** (single-select, tap active chip again to deselect): `Pleasant` (`"pleasant"`), `Neutral` (`"neutral"`), `Unpleasant` (`"unpleasant"`), styled with `@color/dot_mood` accent when selected.
   - **Energy & Sleep** (two independent mutually-exclusive pairs so one sleep chip and one energy chip can be active simultaneously): `Well-rested` (`sleepQuality = "well_rested"`) / `Tired` (`sleepQuality = "poor"`), and `High energy` (`energyLevel = "high"`) / `Low energy` (`energyLevel = "low"`), styled with `@color/dot_wellness` accent when selected.
   - **Physical Symptoms** (multi-select): `Cramps` (`"cramps"`), `Headache` (`"headache"`), `Bloating` (`"bloating"`), `Backache` (`"backache"`), `Tender breasts` (`"tender_breasts"`), styled with `@color/dot_symptom` accent when selected.
4. **And** Tier 3 provides an expandable `{colors.surface-subtle}` (`#F3EFEA` light / `#2B2723` dark) plain-text journal canvas (`{rounded.md}` `12dp` card with `1dp` `@color/border_hairline` stroke, `16sp`, `1.5` line height, no formatting toolbar, no character limit, placeholder `"Write a note for todayвЂ¦"`), remaining accessible above the soft keyboard via API 35/36 window IME insets.
5. **And** tapping `Done` or dismissing the sheet (backdrop tap, swipe down, or Back press) commits all changes atomically across `daily_entries` and `period_logs` in a single Room `@Transaction` within `<= 100ms` вЂ” creating **no** empty `DailyEntry` record if nothing was selected or entered, deleting an existing `DailyEntry` row if all fields were cleared, preserving existing `PeriodLogEntity.id` when updating flow intensity for an already-logged date, skipping writes when nothing changed, and immediately updating the calendar cell's pill bar, status dots, and empty-state prompt card (`card_empty_prompt` hides once any history exists).
6. **And** draft state survives screen rotation via `DailyEntryViewModel` without premature mid-rotation commits, double-tap on a date cell cannot stack duplicate sheets, and hosting the sheet on `CalendarFragment`'s `childFragmentManager` ensures warm-resume Passcode Lock never leaves the sheet floating over `PasscodeAuthFragment`.

## Tasks / Subtasks

- [x] Task 1: Atomic Room `@Transaction` Persistence & Repository Hardening (AC: #1, #5)
  - [x] Update `app/src/main/java/com/example/myfoodtracker/data/dao/DailyEntryDao.kt`:
    - Keep all existing methods (`upsert`, `getByDate`, `getByDateRange`, `deleteByDate`).
    - Add `@Query("SELECT EXISTS(SELECT 1 FROM daily_entries)") fun hasAnyEntries(): Boolean`.
    - Add internal `period_logs` DAO primitives (`insertPeriodLog`, `updatePeriodLogByDate`, `deletePeriodLogByDate`) and `@Transaction fun saveDailyRecord(date: String, entry: DailyEntryEntity?, periodLog: PeriodLogEntity?)` that atomically upserts/deletes `daily_entries` AND updates-in-place (`if (updatePeriodLogByDate(...) == 0) insertPeriodLog(...)`, preserving existing PK `id`) or deletes `period_logs` in a single Room 3 transaction (matching `MealDao.insertMealWithFoods` / `RecipeDao.insertRecipeWithIngredients`).
    - Note: `PeriodLogEntity` columns have no `@ColumnInfo` overrides, so SQL column names are `id`, `date`, `flowIntensity`, `isConfirmed`.
    - Do **NOT** bump `AppDatabase` version (`version = 5` already contains `daily_entries` and `period_logs`) and do **NOT** add `suspend`.
  - [x] Update `app/src/main/java/com/example/myfoodtracker/data/dao/PeriodLogDao.kt`:
    - Keep all existing methods (`upsert`, `getByDate`, `getAll`, `getByDateRange`, `deleteByDate`).
    - Add `@Query("SELECT EXISTS(SELECT 1 FROM period_logs)") fun hasAnyLogs(): Boolean`.
    - Add `@Query("UPDATE period_logs SET flowIntensity = :flowIntensity, isConfirmed = :isConfirmed WHERE date = :date") fun updateByDate(date: String, flowIntensity: String, isConfirmed: Boolean): Int`.
  - [x] Update `app/src/main/java/com/example/myfoodtracker/domain/repository/DailyEntryRepository.kt`:
    - Add `fun hasAnyEntries(): Boolean` and `fun saveDailyRecord(date: LocalDate, entry: DailyEntry?, periodLog: PeriodLog?)`.
  - [x] Update `app/src/main/java/com/example/myfoodtracker/domain/repository/PeriodRepository.kt`:
    - Add `fun hasAnyLogs(): Boolean`.
  - [x] Update `app/src/main/java/com/example/myfoodtracker/data/repository/DailyEntryRepositoryImpl.kt`:
    - Implement `hasAnyEntries()` and `saveDailyRecord(...)` delegating to `dailyEntryDao.saveDailyRecord(...)` (mapping `DailyEntry` and `PeriodLog` to entities via private mappers per AD-3).
    - Harden `LocalDate.parse(date)` via `runCatching` (`mapNotNull` in range queries, `null` fallback in `getEntryByDate`) вЂ” resolves Story 3.2 deferred item.
  - [x] Update `app/src/main/java/com/example/myfoodtracker/data/repository/PeriodRepositoryImpl.kt`:
    - Implement `hasAnyLogs()`.
    - In `upsertLog(log)`: if `log.id == 0L`, check `periodLogDao.getByDate(dateStr)` вЂ” if found, call `periodLogDao.updateByDate(dateStr, log.flowIntensity.name, log.isConfirmed)` and return `existing.id` instead of letting `OnConflictStrategy.REPLACE` regenerate the primary key вЂ” resolves Story 3.2 deferred item.
    - Harden `LocalDate.parse(date)` via `runCatching` (`mapNotNull` / `null`).
  - [x] Update existing unit test fakes and add coverage in:
    - `app/src/test/java/com/example/myfoodtracker/data/repository/DailyEntryRepositoryImplTest.kt` (test `saveDailyRecord` delegation, `hasAnyEntries`, malformed date handling).
    - `app/src/test/java/com/example/myfoodtracker/data/repository/PeriodRepositoryImplTest.kt` (test PK preservation on date update, `hasAnyLogs`, malformed date handling).
    - `app/src/test/java/com/example/myfoodtracker/domain/usecase/GetCalendarMonthUseCaseTest.kt` (update fakes for new repository methods).

- [x] Task 2: Pure-Kotlin Domain Models & UseCases (AC: #1, #2, #3, #4, #5)
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/model/DailyRecord.kt` (zero Android/Room imports):
    - `data class DailyRecord(val date: LocalDate, val dailyEntry: DailyEntry?, val periodLog: PeriodLog?)`
    - Define canonical chip value constants (`object DailyEntryOptions`):
      - Mood: `MOOD_PLEASANT = "pleasant"`, `MOOD_NEUTRAL = "neutral"`, `MOOD_UNPLEASANT = "unpleasant"`
      - Sleep: `SLEEP_WELL_RESTED = "well_rested"`, `SLEEP_TIRED = "poor"`
      - Energy: `ENERGY_HIGH = "high"`, `ENERGY_LOW = "low"`
      - Symptoms: `SYMPTOM_CRAMPS = "cramps"`, `SYMPTOM_HEADACHE = "headache"`, `SYMPTOM_BLOATING = "bloating"`, `SYMPTOM_BACKACHE = "backache"`, `SYMPTOM_TENDER_BREASTS = "tender_breasts"`
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/usecase/GetDailyRecordUseCase.kt`:
    - Injects `PeriodRepository`, `DailyEntryRepository`.
    - `operator fun invoke(date: LocalDate): DailyRecord` вЂ” queries `periodRepository.getLogByDate(date)` (actual DB row only, never bridged gap days per AD-11!) and `dailyEntryRepository.getEntryByDate(date)`.
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/usecase/SaveDailyRecordUseCase.kt`:
    - Injects `DailyEntryRepository`.
    - `operator fun invoke(date: LocalDate, isPeriodActive: Boolean, flowIntensity: FlowIntensity, mood: String?, sleepQuality: String?, energyLevel: String?, symptoms: List<String>, freeformNote: String?, nowMillis: Long = System.currentTimeMillis())`
    - Normalizes `mood`, `sleepQuality`, `energyLevel` (`takeIf { !it.isNullOrBlank() }`), filters blank/duplicate `symptoms` preserving order, and normalizes blank/whitespace-only `freeformNote` to `null` (preserving multi-line content when non-blank).
    - Builds `DailyEntry?`: returns `null` if `mood == null && sleepQuality == null && energyLevel == null && normalizedSymptoms.isEmpty() && normalizedNote == null` (no empty record created; clears existing DB row if previously populated).
    - Builds `PeriodLog?`: returns `PeriodLog(date = date, flowIntensity = flowIntensity, isConfirmed = true)` when `isPeriodActive` is `true`, else `null`.
    - Calls `dailyEntryRepository.saveDailyRecord(date, entry, periodLog)` atomically.
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/usecase/HasCalendarHistoryUseCase.kt`:
    - Injects `PeriodRepository`, `DailyEntryRepository`.
    - `operator fun invoke(): Boolean = periodRepository.hasAnyLogs() || dailyEntryRepository.hasAnyEntries()`.
  - [x] Create unit tests:
    - `app/src/test/java/com/example/myfoodtracker/domain/usecase/GetDailyRecordUseCaseTest.kt`
    - `app/src/test/java/com/example/myfoodtracker/domain/usecase/SaveDailyRecordUseCaseTest.kt` (empty-record suppression, whitespace-only note normalization, clear-to-delete, period toggle ON/OFF with flow intensities, multi-symptom normalization)
    - `app/src/test/java/com/example/myfoodtracker/domain/usecase/HasCalendarHistoryUseCaseTest.kt`

- [x] Task 3: DailyEntryViewModel, Date Formatter & CalendarViewModel History State (AC: #1, #2, #3, #4, #5, #6)
  - [x] Create `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/DailyEntryUiState.kt`:
    - `data class DailyEntryUiState(val date: LocalDate, val isPeriodActive: Boolean = false, val flowIntensity: FlowIntensity = FlowIntensity.MEDIUM, val mood: String? = null, val sleepQuality: String? = null, val energyLevel: String? = null, val symptoms: Set<String> = emptySet(), val freeformNote: String = "", val isDirty: Boolean = false)`
  - [x] Create `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/DailyEntryViewModel.kt`:
    - Context-free ViewModel injecting `GetDailyRecordUseCase` and `SaveDailyRecordUseCase`.
    - `fun loadDate(date: LocalDate)`: idempotent across screen rotation (no-op if already loaded for the same `date`); populates `DailyEntryUiState` from `GetDailyRecordUseCase(date)` (actual `periodLog` row -> `isPeriodActive`, `flowIntensity = periodLog?.flowIntensity ?: FlowIntensity.MEDIUM`; `dailyEntry` -> chips & note; `isDirty = false`).
    - Mutation methods (each marks `isDirty = true` only if state actually changed):
      - `fun setPeriodActive(active: Boolean)`: toggles `isPeriodActive`; when turning ON from OFF, defaults `flowIntensity` to `FlowIntensity.MEDIUM` if not already explicitly chosen during this session.
      - `fun setFlowIntensity(flow: FlowIntensity)`: sets `flowIntensity` and ensures `isPeriodActive = true`.
      - `fun toggleMood(moodKey: String)`: selects `moodKey` or clears to `null` if already selected.
      - `fun toggleSleepQuality(sleepKey: String)`: selects `sleepKey` (`"well_rested"` / `"poor"`) or clears to `null` if already selected (does NOT affect `energyLevel`!).
      - `fun toggleEnergyLevel(energyKey: String)`: selects `energyKey` (`"high"` / `"low"`) or clears to `null` if already selected (does NOT affect `sleepQuality`!).
      - `fun toggleSymptom(symptomKey: String)`: adds/removes `symptomKey` (case-insensitive check) while preserving any other existing/imported symptoms in the set.
      - `fun setFreeformNote(text: String)`: updates `freeformNote` only when value differs from current state (avoids false dirty flag on initial restore!).
    - `fun commitChangesIfNeeded(): Boolean`: if `!isDirty`, returns `false` with zero DB calls; otherwise invokes `SaveDailyRecordUseCase(...)`, resets `isDirty = false`, and returns `true`.
  - [x] Create `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/DailyEntryDateFormatter.kt`:
    - Pure Kotlin formatter `fun formatHeaderDate(date: LocalDate, locale: Locale = Locale.getDefault()): String` formatting e.g. `"Tuesday, Nov 3, 2026"` for `Locale.US` (`DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy", locale)` with title-case first char for non-English locales).
  - [x] Update `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/CalendarUiState.kt`:
    - Add `val hasAnyHistory: Boolean = false`.
  - [x] Update `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/CalendarViewModel.kt`:
    - Inject `HasCalendarHistoryUseCase` alongside `GetCalendarMonthUseCase`.
    - Populate `hasAnyHistory = hasCalendarHistoryUseCase()` in `uiState` (re-evaluated whenever `refreshMonthData()` runs).
  - [x] Update `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt`:
    - Register `factory { GetDailyRecordUseCase(get(), get()) }`, `factory { SaveDailyRecordUseCase(get()) }`, `factory { HasCalendarHistoryUseCase(get(), get()) }`.
    - Register `viewModel { DailyEntryViewModel(get(), get()) }`.
    - Update `viewModel { CalendarViewModel(get(), get()) }`.
  - [x] Create & update ViewModel/formatter unit tests:
    - `app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/DailyEntryViewModelTest.kt` (load existing vs empty, rotation idempotency, period toggle + default Medium flow, mood single-select & deselect, independent sleep vs energy pairs, preserving non-chip imported sleep/energy/symptom values, multi-select symptoms, note whitespace handling, no-op commit when clean, idempotent double-commit guard).
    - `app/src/test/java/com/example/myfoodtracker/presentation/ui/calendar/DailyEntryDateFormatterTest.kt`.
    - Update `app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/CalendarViewModelTest.kt` (pass `HasCalendarHistoryUseCase`, verify `hasAnyHistory` flips from `false` to `true` after saving and refresh).

- [x] Task 4: Material 3 Resources, Theme Overlay & Layout for Unified Daily Entry Sheet (AC: #1, #2, #3, #4)
  - [x] Update `app/src/main/res/values/colors.xml` and `app/src/main/res/values-night/colors.xml`:
    - Add light/dark soft-tinted active chip backgrounds calibrated for `>= 4.5:1` contrast with `@color/ink_primary`:
      - `chip_mood_selected_bg`: `#246E72B5` (light) / `#389397D6` (dark)
      - `chip_wellness_selected_bg`: `#244E8C6F` (light) / `#386DB391` (dark)
      - `chip_symptom_selected_bg`: `#24D4833B` (light) / `#38E59F5E` (dark)
    - Keep all Nutrition tokens (`primary_forest`, `water_primary`, etc.) strictly untouched and unused here.
  - [x] Create ColorStateList selectors under `app/src/main/res/color/`:
    - `selector_chip_mood_bg.xml` / `selector_chip_mood_stroke.xml`
    - `selector_chip_wellness_bg.xml` / `selector_chip_wellness_stroke.xml`
    - `selector_chip_symptom_bg.xml` / `selector_chip_symptom_stroke.xml`
    - `selector_flow_segment_bg.xml` / `selector_flow_segment_text.xml` / `selector_flow_segment_stroke.xml`
    - `selector_period_switch_track.xml` (active `@color/period_confirmed`, inactive `@color/border_hairline`)
  - [x] Update `app/src/main/res/values/dimens.xml`:
    - Add `radius_sheet_top` (`16dp`), `bottom_sheet_max_width` (`560dp`), `daily_entry_sheet_padding` (`16dp`), `daily_entry_tier_spacing` (`12dp`), `daily_entry_chip_spacing` (`8dp`).
  - [x] Update `app/src/main/res/values/themes.xml`:
    - Add `ThemeOverlay.MyNotes.BottomSheetDialog` (parent `ThemeOverlay.Material3.BottomSheetDialog`) referencing `Widget.MyNotes.BottomSheet.Modal` (`android:maxWidth="@dimen/bottom_sheet_max_width"`, `backgroundTint="@color/surface_raised"`, `shapeAppearanceOverlay="@style/ShapeAppearanceOverlay.MyNotes.BottomSheetTop"` with `16dp` rounded top corners and `0dp` bottom corners).
  - [x] Update `app/src/main/res/values/strings.xml`:
    - Reuse existing `flow_spotting`, `flow_light`, `flow_medium`, `flow_heavy` (do NOT duplicate!).
    - Add Daily Entry Sheet strings: `action_done` (`"Done"`), `daily_entry_period_active` (`"Period active today"`), `daily_entry_flow_label` (`"Flow intensity"`), `daily_entry_section_mood` (`"Mood"`), `daily_entry_section_energy_sleep` (`"Energy & Sleep"`), `daily_entry_section_symptoms` (`"Physical Symptoms"`), `daily_entry_section_journal` (`"Journal"`), `daily_entry_note_hint` (`"Write a note for todayвЂ¦"`), `daily_entry_saved` (`"Saved."`), chip labels (`mood_pleasant`, `mood_neutral`, `mood_unpleasant`, `sleep_well_rested`, `sleep_tired`, `energy_high`, `energy_low`, `symptom_cramps`, `symptom_headache`, `symptom_bloating`, `symptom_backache`, `symptom_tender_breasts`), and accessibility content descriptions (`cd_daily_entry_done`, `cd_daily_entry_period_switch`, `cd_daily_entry_flow_selector`, `cd_daily_entry_note`).
  - [x] Create `app/src/main/res/layout/fragment_daily_entry_bottom_sheet.xml`:
    - Root container (`@color/surface_raised`), subtle centered drag handle (`32dp x 4dp`, `@color/border_hairline`, `importantForAccessibility="no"`).
    - Sticky Header row: formatted date `TextView` (`@+id/tv_entry_date`, `TextAppearance.Material3.TitleMedium`, `@color/ink_primary`) + `Done` `MaterialButton` (`@+id/btn_done`, `Widget.Material3.Button.TextButton`, `minHeight="@dimen/min_touch_target"`, `@color/period_confirmed`).
    - `1dp` `@color/border_hairline` divider below header.
    - `NestedScrollView` (`@+id/scroll_daily_entry_content`, `clipToPadding="false"`, `16dp` padding) containing:
      - **Tier 1 (`@+id/card_period_section`)**: `MaterialCardView` (`12dp` radius, `1dp` hairline stroke, `0dp` elevation) with `"Period active today"` label + `MaterialSwitch` (`@+id/switch_period_active`, `minHeight="48dp"`) and collapsible flow container (`@+id/layout_flow_selector`, `visibility="gone"`): 4 `{rounded.sm}` (`8dp`) selectable `MaterialButton` segments (`@+id/btn_flow_spotting`, `@+id/btn_flow_light`, `@+id/btn_flow_medium`, `@+id/btn_flow_heavy`, each `minHeight="48dp"`) laid out in a wrapping `ChipGroup` or horizontal `Flow` / `HorizontalScrollView` (`fillViewport="true"`) so 200% font scale never clips labels.
      - **Tier 2 вЂ” Quick Check-in Chips**:
        - **Mood**: Section header (`TitleMedium`) + `ChipGroup` (`@+id/chip_group_mood`, `singleSelection="true"`, `selectionRequired="false"`, `chipSpacing="8dp"`) with 3 filter `Chip`s (`@+id/chip_mood_pleasant`, `@+id/chip_mood_neutral`, `@+id/chip_mood_unpleasant`, `8dp` corner radius, `ensureMinTouchTargetSize="true"`, `chipMinTouchTargetSize="48dp"`).
        - **Energy & Sleep**: Section header (`TitleMedium`) + `ChipGroup` (`@+id/chip_group_energy_sleep`, **`singleSelection="false"`** вЂ” ViewModel enforces sleep-pair and energy-pair exclusivity!) with 4 filter `Chip`s (`@+id/chip_sleep_well_rested`, `@+id/chip_sleep_tired`, `@+id/chip_energy_high`, `@+id/chip_energy_low`).
        - **Physical Symptoms**: Section header (`TitleMedium`) + `ChipGroup` (`@+id/chip_group_symptoms`, `singleSelection="false"`) with 5 filter `Chip`s (`@+id/chip_symptom_cramps`, `@+id/chip_symptom_headache`, `@+id/chip_symptom_bloating`, `@+id/chip_symptom_backache`, `@+id/chip_symptom_tender_breasts`).
      - **Tier 3 вЂ” Freeform Journal Canvas**:
        - Section header (`TitleMedium`, `@string/daily_entry_section_journal`).
        - `MaterialCardView` (`@color/surface_subtle`, `12dp` radius, `1dp` `@color/border_hairline` stroke, `0dp` elevation) containing expandable plain-text `EditText` (`@+id/et_freeform_note`, transparent background, `16sp`, `lineSpacingMultiplier="1.5"`, `minLines="4"`, no `maxLines`, no `maxLength`, `inputType="textMultiLine|textCapSentences"`, hint `@string/daily_entry_note_hint`).

- [x] Task 5: DailyEntryBottomSheet Implementation & CalendarFragment Integration (AC: #1, #2, #3, #4, #5, #6)
  - [x] Create `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/DailyEntryBottomSheet.kt`:
    - Extends `BottomSheetDialogFragment`, overrides `getTheme()` -> `R.style.ThemeOverlay_MyNotes_BottomSheetDialog`.
    - `companion object` with `const val TAG = "DailyEntryBottomSheet"`, `const val REQUEST_KEY_SAVED = "daily_entry_saved"`, `const val EXTRA_SAVED_DATE = "saved_date"`, `fun newInstance(date: LocalDate): DailyEntryBottomSheet`. Parse `ARG_DATE` defensively via `runCatching { LocalDate.parse(...) }.getOrNull()` and dismiss gracefully if missing/malformed.
    - View Binding lifecycle safety: nullify `_binding = null` in `onDestroyView()` (AD-5); observe `viewModel.uiState` with `viewLifecycleOwner`.
    - Configure `BottomSheetDialog` in `onCreateDialog` / `onStart`:
      - Set `behavior.state = BottomSheetBehavior.STATE_EXPANDED`, `behavior.skipCollapsed = true`.
      - Apply `behavior.maxHeight = (resources.displayMetrics.heightPixels * 0.85f).toInt()` and `behavior.maxWidth = resources.getDimensionPixelSize(R.dimen.bottom_sheet_max_width)`.
      - Check Reduce Motion (`Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f`): if enabled, set `dialog.window?.setWindowAnimations(0)` and skip layout transitions on flow selector visibility toggle.
      - Apply API 35/36 edge-to-edge IME + systemBars bottom inset padding via `ViewCompat.setOnApplyWindowInsetsListener` so Tier 3 journal canvas stays clear of the soft keyboard.
    - Bind UI controls bidirectionally with guards to prevent feedback loops (`isUpdatingFromState` flag when setting checked states programmatically; restore `etFreeformNote` text from `viewModel.uiState` **before** attaching `doAfterTextChanged` listener so rotation preserves draft text cleanly).
    - Update `cardPeriodSection` card background color between `@color/period_predicted` (active) and `@color/surface_subtle` (inactive).
    - Commit lifecycle:
      - `commitAndNotifyIfNeeded()` calls `viewModel.commitChangesIfNeeded()`; if `true` and `isAdded`, calls `setFragmentResult(REQUEST_KEY_SAVED, bundleOf(EXTRA_SAVED_DATE to targetDate.toString()))` (which routes via `parentFragmentManager` directly to `CalendarFragment.childFragmentManager.setFragmentResultListener(...)` вЂ” do NOT use `requireActivity().supportFragmentManager`).
      - Call `commitAndNotifyIfNeeded()` on `Done` click (followed by `dismiss()`), in `onDismiss(dialog)` when `activity?.isChangingConfigurations != true`, and in `onStop()` when `activity?.isChangingConfigurations != true` (so backgrounding/warm-resume lock never drops typed notes). Because `commitChangesIfNeeded()` resets `isDirty = false`, repeated calls are safe no-ops!
  - [x] Update `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarFragment.kt`:
    - In `onViewCreated`: register `childFragmentManager.setFragmentResultListener(DailyEntryBottomSheet.REQUEST_KEY_SAVED, viewLifecycleOwner)` -> calls `calendarViewModel.refreshMonthData()` and announces `@string/daily_entry_saved` for TalkBack on `binding.root`.
    - In `setupPager()` day click callback: call `calendarViewModel.selectDay(day)` and open `DailyEntryBottomSheet.newInstance(day.date).show(childFragmentManager, DailyEntryBottomSheet.TAG)` only if `childFragmentManager.findFragmentByTag(DailyEntryBottomSheet.TAG) == null`.
    - In `observeUiState()`: set `binding.cardEmptyPrompt.visibility = if (state.hasAnyHistory) View.GONE else View.VISIBLE` (resolves Story 3.2 deferred item!).

- [x] Task 6: Instrumented DAO Test & Automated Verification (AC: #1..#6)
  - [x] Create `app/src/androidTest/java/com/example/myfoodtracker/data/dao/DailyEntryDaoTest.kt`:
    - Uses `Room.inMemoryDatabaseBuilder` (closed in `tearDown()`) to verify `DailyEntryDao.saveDailyRecord` atomic commit of `daily_entries` + `period_logs`, deletion when `entry == null` / `periodLog == null`, and PK `id` preservation on `period_logs` flow update.
  - [x] Run `.\gradlew.bat testDebugUnitTest` вЂ” verify ALL existing and new JVM unit tests pass.
  - [x] Run `.\gradlew.bat compileDebugSources :app:assembleDebug :app:assembleDebugAndroidTest` вЂ” verify clean compilation and APK/test-APK assembly with zero warnings/errors.
  - [x] Document explicit manual on-device testing checklist in Completion Notes (no Android emulator execution per workspace policy).

### Review Findings

- [x] [Review][Patch] `[high]` `NestedScrollView` without `layout_weight` clips bottom journal content and IME padding at `85vh` `maxHeight` [app/src/main/res/layout/fragment_daily_entry_bottom_sheet.xml:59-64]
- [x] [Review][Patch] `[high]` Double-tap race can stack duplicate sheets and unchecked `show()`/`dismiss()` can throw `IllegalStateException` after state save [app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarFragment.kt:81-84]
- [x] [Review][Patch] `[high]` `et_freeform_note` sets both `android:contentDescription` and `android:hint` (overrides TalkBack text readout), section headers lack `accessibilityHeading`, and period switch lacks `labelFor` [app/src/main/res/layout/fragment_daily_entry_bottom_sheet.xml:464-478]
- [x] [Review][Patch] `[medium]` Opaque root `LinearLayout` background (`@color/surface_raised`) obscures `16dp` rounded top corners of the bottom sheet [app/src/main/res/layout/fragment_daily_entry_bottom_sheet.xml:8]
- [x] [Review][Patch] `[medium]` Reverting edits to initial state (or entering whitespace-only note on a clean day) still triggers DB write and `"Saved."` result [app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/DailyEntryViewModel.kt:25-136]
- [x] [Review][Patch] `[medium]` Saved non-`MEDIUM` flow intensity is overwritten with `MEDIUM` when toggling period OFF and back ON [app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/DailyEntryViewModel.kt:30-57]
- [x] [Review][Patch] `[medium]` Case-variant duplicate symptoms and untrimmed mood/sleep/energy tokens can persist duplicates and leave symptom chips stuck checked [app/src/main/java/com/example/myfoodtracker/domain/usecase/SaveDailyRecordUseCase.kt:23-28]
- [x] [Review][Patch] `[medium]` Deprecated `resources.displayMetrics.heightPixels` ignores multi-window/split-screen bounds when computing `85vh` `maxHeight` [app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/DailyEntryBottomSheet.kt:63]
- [x] [Review][Patch] `[low]` Unvalidated date mismatch between `date` parameter and `entry.date`/`periodLog.date` in `DailyEntryDao.saveDailyRecord` [app/src/main/java/com/example/myfoodtracker/data/dao/DailyEntryDao.kt:39-62]
- [x] [Review][Patch] `[low]` `PeriodRepositoryImpl.upsertLog` ignores zero-row return value from `updateByDate` instead of falling back to `upsert` [app/src/main/java/com/example/myfoodtracker/data/repository/PeriodRepositoryImpl.kt:24-34]
- [x] [Review][Patch] `[low]` `renderState()` re-formats header date (allocating `DateTimeFormatter`) on every keystroke, and `DailyEntryViewModelTest`'s `FakeDailyEntryRepository` ignores `periodLog` [app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/DailyEntryBottomSheet.kt:196]

## Dev Notes

### Why This Story Exists (Root Cause & Goals)
- Stories 3.1 and 3.2 built the 7-column monthly calendar grid, confirmed period pill bars, and category status dots, plus the `PeriodRepository`/`DailyEntryRepository` foundation. Currently, tapping a day cell in `CalendarFragment` only calls `calendarViewModel.selectDay(day)` and opens nothing, and `card_empty_prompt` stays permanently visible.
- Story 3.3 delivers the complete interactive journaling loop (FR-4, FR-5, FR-6, FR-7; UX-DR7, UX-DR11, UX-DR12): tapping any calendar date opens `DailyEntryBottomSheet` in `<= 100ms`, lets the user log period flow, mood, energy & sleep, physical symptoms, and a freeform note in under 15 seconds, commits atomically to Room DB on `Done` or dismiss, and immediately refreshes the calendar cell's pill bar, status dots, and empty-state prompt.
- This story also resolves two Story 3.2 deferred items explicitly earmarked for Story 3.3 in `_bmad-output/implementation-artifacts/deferred-work.md`:
  1. Hiding `card_empty_prompt` once period or daily-entry history exists.
  2. Hardening `LocalDate.parse` and preventing `PeriodLogDao`'s `OnConflictStrategy.REPLACE` from regenerating auto-generated PK `id` when updating flow intensity for an existing date.

### Architecture Compliance & Guardrails
- **AD-1 (Clean Architecture Layer Boundaries):**
  - `DailyRecord`, `DailyEntryOptions`, `GetDailyRecordUseCase`, `SaveDailyRecordUseCase`, and `HasCalendarHistoryUseCase` live in `domain/` with **zero** `android.*` or `androidx.room3.*` imports.
  - `DailyEntryBottomSheet` and `DailyEntryViewModel` never reference Room DAOs or Entities directly вЂ” all persistence routes through UseCases.
- **AD-2 (Synchronous Room 3.0.3 DB Access & Transactions):**
  - `AppDatabase` (`version = 5`, `exportSchema = true`) runs with `.allowMainThreadQueries()`. **Do NOT use `suspend` or coroutines** for local Room DAO calls, and **do NOT use legacy `RoomDatabase.runInTransaction`** (Room 3.0.3 uses `androidx.room3` + `@Transaction` default-body methods on `@Dao` interfaces, established in `MealDao.insertMealWithFoods`, `RecipeDao.insertRecipeWithIngredients`, and `UserProfileDao.insertUserWithGoal`).
  - Place `@Transaction fun saveDailyRecord(date: String, entry: DailyEntryEntity?, periodLog: PeriodLogEntity?)` on `DailyEntryDao` (same `AppDatabase`, zero schema version bump!).
- **AD-3 (Domain Model Decoupling):**
  - Entity <-> domain mapping stays private inside `DailyEntryRepositoryImpl` and `PeriodRepositoryImpl`.
- **AD-4 (UseCase Factory Pattern):**
  - Every UseCase exposes `operator fun invoke()` and is registered as `factory` in `AppModule.kt`.
- **AD-5 (Fragment View Binding Lifecycle Safety):**
  - `DailyEntryBottomSheet` MUST set `_binding = null` in `onDestroyView()` and observe `LiveData` with `viewLifecycleOwner`.
- **AD-6 (Centralized Koin DI):**
  - Register all new UseCases and `DailyEntryViewModel` centrally in `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt`. Inject `DailyEntryViewModel` via `by viewModel()`.
- **AD-9 (No Schema Version Bump):**
  - `daily_entries` and `period_logs` tables already exist in `AppDatabase` v5 (`app/schemas/.../5.json`). Do NOT modify entity columns, table names, indices, or `AppDatabase` version.
- **AD-10 (Nutrition Module Isolation):**
  - Zero touches to Nutrition files (`DashboardFragment`, `MealRepository`, `FoodSearchBottomSheet`, etc.) and zero Nutrition color tokens (`#1B4D3E`, `#0288D1`) in the Daily Entry Sheet.
- **AD-11 (Bridged Gap Day Contract):**
  - `GetCalendarMonthUseCase` visually bridges 1-day gaps between logged period days in the calendar pill bar without mutating `period_logs`. `GetDailyRecordUseCase` MUST query `PeriodRepository.getLogByDate(date)` directly so tapping a bridged gap day opens the sheet with *"Period active today"* OFF (reflecting the actual `period_logs` table).

### Canonical Data Mapping Contract (CRITICAL вЂ” Prevent Misalignment!)
Must align verbatim with `DailyEntryEntity.kt`, `EXPERIENCE.md В§5`, `addendum.md`, and `GetCalendarMonthUseCase.kt`:
- **Period (`PeriodLog`):** `date: LocalDate`, `flowIntensity: FlowIntensity` (`SPOTTING`, `LIGHT`, `MEDIUM` [default], `HEAVY`), `isConfirmed = true`. Toggling OFF deletes the `period_logs` row for `date`.
- **Mood (`DailyEntry.mood`, single-select nullable):**
  - `Pleasant` -> `"pleasant"`
  - `Neutral` -> `"neutral"`
  - `Unpleasant` -> `"unpleasant"`
- **Energy & Sleep (TWO independent mutually-exclusive pairs under one visual section!):**
  - Sleep pair -> `DailyEntry.sleepQuality`: `Well-rested` -> `"well_rested"`, `Tired` -> `"poor"`
  - Energy pair -> `DailyEntry.energyLevel`: `High energy` -> `"high"`, `Low energy` -> `"low"`
  - **CRITICAL:** Do NOT set `app:singleSelection="true"` on `chip_group_energy_sleep`! A user must be able to select `"Well-rested"` AND `"High energy"` (or `"Well-rested"` AND `"Low energy"`) simultaneously, while `DailyEntryViewModel` enforces exclusivity within each pair.
  - If a pre-existing/imported `DailyEntry` holds another value (e.g., `"average"`, `"moderate"`, `"exhausted"`), preserve it untouched unless the user explicitly taps a chip in that pair.
- **Physical Symptoms (`DailyEntry.symptoms: List<String>`, multi-select):**
  - `Cramps` -> `"cramps"`
  - `Headache` -> `"headache"`
  - `Bloating` -> `"bloating"`
  - `Backache` -> `"backache"`
  - `Tender breasts` -> `"tender_breasts"`
  - Preserve any extra non-standard imported symptom strings already stored in `DailyEntry.symptoms` when toggling standard chips.
- **Freeform Note (`DailyEntry.freeformNote`):**
  - Plain text, no character limit. Blank/whitespace-only normalizes to `null` (matching `GetCalendarMonthUseCase`'s `!entry.freeformNote.isNullOrBlank()`).
- **Empty Record Suppression & Delete-on-Clear:**
  - If all fields of `DailyEntry` are null/empty after normalization, `SaveDailyRecordUseCase` passes `entry = null` to `saveDailyRecord`, creating no row if none existed and deleting the row if one previously existed.
  - If `!isDirty` when `Done`/dismiss fires, skip DB write and fragment result entirely.

### Existing Files to Touch (Current State -> Changes -> Preserved Behaviors)

1. `app/src/main/java/com/example/myfoodtracker/data/dao/DailyEntryDao.kt` (**UPDATE**):
   - **Current state:** `upsert`, `getByDate`, `getByDateRange`, `deleteByDate`.
   - **What changes:** Add `hasAnyEntries()`, `period_logs` helper queries/mutations, and `@Transaction fun saveDailyRecord(date: String, entry: DailyEntryEntity?, periodLog: PeriodLogEntity?)`.
   - **Preserve:** All existing DAO method signatures and SQL queries.
2. `app/src/main/java/com/example/myfoodtracker/data/dao/PeriodLogDao.kt` (**UPDATE**):
   - **Current state:** `upsert` (`REPLACE`), `getByDate`, `getAll`, `getByDateRange`, `deleteByDate`.
   - **What changes:** Add `hasAnyLogs()` and `updateByDate(date, flowIntensity, isConfirmed)`.
   - **Preserve:** All existing DAO method signatures.
3. `app/src/main/java/com/example/myfoodtracker/domain/repository/DailyEntryRepository.kt` & `PeriodRepository.kt` (**UPDATE**):
   - **Current state:** CRUD methods per repository.
   - **What changes:** Add `hasAnyEntries()` + `saveDailyRecord(date, entry, periodLog)` to `DailyEntryRepository`, and `hasAnyLogs()` to `PeriodRepository`.
   - **Preserve:** Existing method signatures for Story 3.2 and future Epic 4/5 callers.
4. `app/src/main/java/com/example/myfoodtracker/data/repository/DailyEntryRepositoryImpl.kt` & `PeriodRepositoryImpl.kt` (**UPDATE**):
   - **Current state:** Direct DAO delegation with unguarded `LocalDate.parse`; `PeriodRepositoryImpl.upsertLog` passes `id = 0` to `REPLACE`.
   - **What changes:** Implement `hasAnyEntries()`, `hasAnyLogs()`, `saveDailyRecord(...)`; preserve PK `id` on date update in `PeriodRepositoryImpl.upsertLog`; guard `LocalDate.parse` with `runCatching`.
   - **Preserve:** Existing case-insensitive `FlowIntensity` fallback to `MEDIUM` and private entity-to-domain mappers.
5. `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/CalendarUiState.kt` & `CalendarViewModel.kt` (**UPDATE**):
   - **Current state:** `CalendarViewModel` injects `GetCalendarMonthUseCase`, caches up to 6 months in `monthCache`, exposes `uiState`, `displayedYearMonth`, `selectedDate`, `getMonthData`, `getMonthDays`, `refreshMonthData`, `refreshLocale`, `selectDay`.
   - **What changes:** Add `hasAnyHistory: Boolean = false` to `CalendarUiState`; inject `HasCalendarHistoryUseCase` into `CalendarViewModel` and populate `hasAnyHistory` in `uiState`.
   - **Preserve:** Month LRU cache, midnight rollover invalidation, locale refresh, pager clamping.
6. `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarFragment.kt` (**UPDATE**):
   - **Current state:** Day tap calls `calendarViewModel.selectDay(day)` only; `card_empty_prompt` is always visible; `observeUiState` notifies `[targetPosition - 1, targetPosition + 1]` when `state.monthData != lastRenderedMonthData`.
   - **What changes:** Register `childFragmentManager.setFragmentResultListener(DailyEntryBottomSheet.REQUEST_KEY_SAVED, viewLifecycleOwner)` -> `calendarViewModel.refreshMonthData()` + TalkBack `"Saved."` announcement; open `DailyEntryBottomSheet.newInstance(day.date)` on `childFragmentManager` (guarded against double-tap); toggle `binding.cardEmptyPrompt.visibility` from `state.hasAnyHistory`.
   - **Preserve:** Session/passcode guard in `onViewCreated`, `onResume` refresh, ViewPager2 cleanup in `onDestroyView`.
7. `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt` (**UPDATE**):
   - **Current state:** Registers `PeriodRepository`, `DailyEntryRepository`, `GetCalendarMonthUseCase`, `CalendarViewModel(get())`.
   - **What changes:** Register `GetDailyRecordUseCase`, `SaveDailyRecordUseCase`, `HasCalendarHistoryUseCase`, `DailyEntryViewModel`, and update `CalendarViewModel(get(), get())`.
   - **Preserve:** All DB builders, Nutrition, Auth, Backup, and Settings registrations.
8. `app/src/main/res/values/colors.xml`, `values-night/colors.xml`, `values/dimens.xml`, `values/themes.xml`, `values/strings.xml` (**UPDATE**):
   - **Current state:** Warm MyNotes light/dark palette, `flow_spotting`..`flow_heavy` strings already defined at lines 282вЂ“285 of `strings.xml`, `Theme.MyFoodTracker` base theme.
   - **What changes:** Add chip selected fill tokens, bottom sheet dimensions, `ThemeOverlay.MyNotes.BottomSheetDialog` (`16dp` top corners, `560dp` max width, `@color/surface_raised`), and Daily Entry Sheet strings/a11y labels.
   - **Preserve:** All existing tokens, legacy aliases, and `flow_*` strings (reuse, don't duplicate).

### Android 15/16 (API 35/36) & Material Components 1.10.0 Specifics
- **Edge-to-Edge Soft Keyboard (IME) Insets:** Because `minSdk = 35` and `targetSdk = 36`, legacy `SOFT_INPUT_ADJUST_RESIZE` alone can fail to clear the IME over a `BottomSheetDialog` on edge-to-edge screens. Attach `ViewCompat.setOnApplyWindowInsetsListener` to the sheet's scrollable container (or root) and apply `maxOf(ime.bottom, systemBars.bottom)` as bottom padding so Tier 3's freeform journal `EditText` always stays visible above the keyboard.
- **Responsive Max Width (`560dp`) & Max Height (`85vh`):** Material Components `1.10.0` `BottomSheetBehavior` natively supports `behavior.maxWidth` and `behavior.maxHeight` (plus `android:maxWidth="560dp"` in `Widget.MyNotes.BottomSheet.Modal`). Also set `behavior.state = BottomSheetBehavior.STATE_EXPANDED` and `behavior.skipCollapsed = true` in `onStart` / `onShowListener` so the sheet opens smoothly in a single fluid state without half-collapsed clipping.
- **Reduce Motion (`UX-DR11`):** Check `Settings.Global.getFloat(requireContext().contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f`. When true, call `dialog.window?.setWindowAnimations(0)` and skip transition animations when showing/hiding the Tier 1 flow selector.
- **Warm-Resume Passcode Lock Compatibility:** Showing `DailyEntryBottomSheet` via `CalendarFragment`'s **`childFragmentManager`** (NOT `parentFragmentManager`) guarantees that if Passcode Lock triggers on warm-resume (`MainActivity.routeToPasscodeGate` pops `calendarFragment`), the sheet is torn down with its parent fragment and never leaks journal content over the lock screen. Committing in `onStop()` (when `activity?.isChangingConfigurations != true`) ensures typed text is still safely persisted before teardown.
- **Rotation Draft Preservation (Lesson from Story 8.2):** Restore `etFreeformNote` text from `viewModel.uiState` **before** attaching `doAfterTextChanged` so View restoration / rotation never triggers spurious `isDirty` writes or overwrites draft text.

### Previous Story & Git Intelligence (Stories 3.1 & 3.2 вЂ” commit `b212efd`)
- Commit `b212efd` introduced the full Calendar package (`presentation/ui/calendar/`, `CalendarViewModel`, `GetCalendarMonthUseCase`, `PeriodRepositoryImpl`, `DailyEntryRepositoryImpl`).
- Key review lessons from Story 3.2 to follow from the start:
  1. Keep `domain/` 100% free of `presentation/` and Android `R` imports (Story 3.2 review caught Android `R` leakage into `GetCalendarMonthUseCase`).
  2. Never hardcode English UI strings or colors in Kotlin/XML вЂ” centralize everything in `res/values/strings.xml`, `res/values/colors.xml`, `res/values-night/colors.xml`, and `res/color/*.xml`.
  3. Update ALL 4 test files containing hand-rolled fakes (`DailyEntryRepositoryImplTest`, `PeriodRepositoryImplTest`, `GetCalendarMonthUseCaseTest`, `CalendarViewModelTest`) whenever repository/DAO interfaces gain methods.
  4. `CalendarFragment.observeUiState()` compares `lastRenderedMonthData != state.monthData` before notifying `CalendarPagerAdapter`. Any mutation that adds/removes a period pill, changes flow intensity, or changes dot/note presence alters `CalendarDay` (a `data class`) and automatically refreshes `[targetPosition - 1, targetPosition + 1]`.

### Anti-Patterns to Avoid
- **DO NOT** use `suspend` functions or coroutines for local Room DB queries/writes (violates AD-2 and `project-context.md`).
- **DO NOT** bump `AppDatabase` version or change `DailyEntryEntity`/`PeriodLogEntity` schema вЂ” v5 already has both tables.
- **DO NOT** set `app:singleSelection="true"` on the Energy & Sleep `ChipGroup` вЂ” sleep (`Well-rested`/`Tired`) and energy (`High energy`/`Low energy`) are independent pairs.
- **DO NOT** show `DailyEntryBottomSheet` on `parentFragmentManager` вЂ” always use `childFragmentManager` so warm-resume Passcode Lock tears it down cleanly.
- **DO NOT** commit changes in `onDestroyView()` вЂ” that fires during screen rotation; commit only on `Done`, `onDismiss` (`!isChangingConfigurations`), and `onStop` (`!isChangingConfigurations`) using idempotent `commitChangesIfNeeded()`.
- **DO NOT** duplicate `flow_spotting`/`flow_light`/`flow_medium`/`flow_heavy` strings вЂ” they already exist in `strings.xml`.
- **DO NOT** add streak counters, celebratory toasts, fertility cues, or Nutrition palette colors (`#1B4D3E`, `#0288D1`).
- **DO NOT** launch or run the Android emulator (workspace no-emulator policy; verify with JVM tests + compile/APK assembly + manual on-device test notice).

### Project Structure Notes
- New files align with `ARCHITECTURE-SPINE.md` Structural Seed:
  - `domain/model/DailyRecord.kt`
  - `domain/usecase/GetDailyRecordUseCase.kt`, `SaveDailyRecordUseCase.kt`, `HasCalendarHistoryUseCase.kt`
  - `presentation/viewmodel/DailyEntryUiState.kt`, `DailyEntryViewModel.kt`
  - `presentation/ui/calendar/DailyEntryBottomSheet.kt`, `DailyEntryDateFormatter.kt`
  - `res/layout/fragment_daily_entry_bottom_sheet.xml`
  - `res/color/selector_*.xml`
  - `app/src/test/...` (JVM unit tests) and `app/src/androidTest/.../DailyEntryDaoTest.kt` (Room in-memory DAO test)

### References
- [Source: _bmad-output/planning-artifacts/epics.md#Story 3.3]
- [Source: _bmad-output/planning-artifacts/prds/prd-MyFoodTracker-2026-10-31/prd.md#FR-4, FR-5, FR-6, FR-7, NFR-2, NFR-3]
- [Source: _bmad-output/planning-artifacts/prds/prd-MyFoodTracker-2026-10-31/addendum.md#1.1 New Room Database Entities]
- [Source: _bmad-output/planning-artifacts/architecture/architecture-MyFoodTracker-2026-09-06/ARCHITECTURE-SPINE.md#AD-1, AD-2, AD-3, AD-4, AD-5, AD-6, AD-9, AD-10, AD-11]
- [Source: _bmad-output/planning-artifacts/ux-designs/ux-MyFoodTracker-2026-09-06/DESIGN.md#5. Unified Daily Entry Sheet]
- [Source: _bmad-output/planning-artifacts/ux-designs/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md#5. Unified Daily Entry Sheet, State Patterns, Accessibility Floor, Responsive & Platform, Flow 1, Flow 2]
- [Source: _bmad-output/implementation-artifacts/3-2-confirmed-period-pill-bars-and-category-status-dots-on-calendar.md]
- [Source: _bmad-output/implementation-artifacts/deferred-work.md#Deferred from: code review of 3-2]
- [Source: _bmad-output/project-context.md#Technology Stack & Critical Implementation Rules]

## Dev Agent Record

### Agent Model Used

Gemini 4 Hydrogen (Medium)

### Debug Log References

- `.\gradlew.bat testDebugUnitTest compileDebugSources :app:assembleDebug :app:assembleDebugAndroidTest` -> `BUILD SUCCESSFUL in 15s` (all JVM unit tests passed, debug APK and androidTest APK assembled).

### Completion Notes List

- Implemented atomic Room `@Transaction` persistence in `DailyEntryDao.saveDailyRecord`, PK-preserving updates in `PeriodLogDao.updateByDate` / `PeriodRepositoryImpl.upsertLog`, and `runCatching` date parsing hardening in `DailyEntryRepositoryImpl` and `PeriodRepositoryImpl`.
- Added pure-Kotlin domain models (`DailyRecord`, `DailyEntryOptions`) and use cases (`GetDailyRecordUseCase`, `SaveDailyRecordUseCase`, `HasCalendarHistoryUseCase`) with full JVM unit test coverage.
- Implemented `DailyEntryViewModel`, `DailyEntryUiState`, `DailyEntryDateFormatter`, `CalendarUiState.hasAnyHistory`, and `CalendarViewModel` history tracking, registered in `AppModule.kt`.
- Built Material 3 bottom sheet resources (light/dark chip colors, ColorStateList selectors, dimensions, `ThemeOverlay.MyNotes.BottomSheetDialog`, strings, and `fragment_daily_entry_bottom_sheet.xml`) and `DailyEntryBottomSheet` integrated with `CalendarFragment` via `childFragmentManager` + `setFragmentResultListener`.
- Added instrumented `DailyEntryDaoTest` (`Room.inMemoryDatabaseBuilder`).
- **Manual / On-Device Testing Required (No Emulator Policy):**
  - Verify `DailyEntryDaoTest` on a physical Android device via `.\gradlew.bat connectedDebugAndroidTest`.
  - Verify `DailyEntryBottomSheet` opens smoothly (`<= 100ms`), respects `85vh` max height and `560dp` max width on tablets/foldables, keeps Tier 3 journal above soft keyboard (IME insets), honors Reduce Motion (`ANIMATOR_DURATION_SCALE = 0`), preserves draft state across screen rotation, prevents double-tap stacking, and tears down cleanly on warm-resume Passcode Lock.

### File List

- `app/src/main/java/com/example/myfoodtracker/data/dao/DailyEntryDao.kt` (modified)
- `app/src/main/java/com/example/myfoodtracker/data/dao/PeriodLogDao.kt` (modified)
- `app/src/main/java/com/example/myfoodtracker/domain/repository/DailyEntryRepository.kt` (modified)
- `app/src/main/java/com/example/myfoodtracker/domain/repository/PeriodRepository.kt` (modified)
- `app/src/main/java/com/example/myfoodtracker/data/repository/DailyEntryRepositoryImpl.kt` (modified)
- `app/src/main/java/com/example/myfoodtracker/data/repository/PeriodRepositoryImpl.kt` (modified)
- `app/src/main/java/com/example/myfoodtracker/domain/model/DailyRecord.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/domain/usecase/GetDailyRecordUseCase.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/domain/usecase/SaveDailyRecordUseCase.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/domain/usecase/HasCalendarHistoryUseCase.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/DailyEntryUiState.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/DailyEntryViewModel.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/DailyEntryDateFormatter.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/CalendarUiState.kt` (modified)
- `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/CalendarViewModel.kt` (modified)
- `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt` (modified)
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/DailyEntryBottomSheet.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarFragment.kt` (modified)
- `app/src/main/res/values/colors.xml` (modified)
- `app/src/main/res/values-night/colors.xml` (modified)
- `app/src/main/res/values/dimens.xml` (modified)
- `app/src/main/res/values/themes.xml` (modified)
- `app/src/main/res/values/strings.xml` (modified)
- `app/src/main/res/color/selector_chip_mood_bg.xml` (new)
- `app/src/main/res/color/selector_chip_mood_stroke.xml` (new)
- `app/src/main/res/color/selector_chip_wellness_bg.xml` (new)
- `app/src/main/res/color/selector_chip_wellness_stroke.xml` (new)
- `app/src/main/res/color/selector_chip_symptom_bg.xml` (new)
- `app/src/main/res/color/selector_chip_symptom_stroke.xml` (new)
- `app/src/main/res/color/selector_flow_segment_bg.xml` (new)
- `app/src/main/res/color/selector_flow_segment_text.xml` (new)
- `app/src/main/res/color/selector_flow_segment_stroke.xml` (new)
- `app/src/main/res/color/selector_period_switch_track.xml` (new)
- `app/src/main/res/layout/fragment_daily_entry_bottom_sheet.xml` (new)
- `app/src/test/java/com/example/myfoodtracker/data/repository/DailyEntryRepositoryImplTest.kt` (modified)
- `app/src/test/java/com/example/myfoodtracker/data/repository/PeriodRepositoryImplTest.kt` (modified)
- `app/src/test/java/com/example/myfoodtracker/domain/usecase/GetCalendarMonthUseCaseTest.kt` (modified)
- `app/src/test/java/com/example/myfoodtracker/domain/usecase/GetDailyRecordUseCaseTest.kt` (new)
- `app/src/test/java/com/example/myfoodtracker/domain/usecase/SaveDailyRecordUseCaseTest.kt` (new)
- `app/src/test/java/com/example/myfoodtracker/domain/usecase/HasCalendarHistoryUseCaseTest.kt` (new)
- `app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/DailyEntryViewModelTest.kt` (new)
- `app/src/test/java/com/example/myfoodtracker/presentation/ui/calendar/DailyEntryDateFormatterTest.kt` (new)
- `app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/CalendarViewModelTest.kt` (modified)
- `app/src/androidTest/java/com/example/myfoodtracker/data/dao/DailyEntryDaoTest.kt` (new)

### Change Log

- **2026-11-29:** Implemented Story 3.3 (Unified Daily Entry Sheet with Period Flow, Check-in Chips, Freeform Journal, atomic Room `@Transaction` persistence, and `CalendarFragment` integration). Status moved to `review`.
