---
ticket: 2
status: done
type: feature
baseline_revision: 8e9267462785172996a3c9f1ecc7da9469394e7d
---

# Story 3.2: Confirmed Period Pill Bars & Category Status Dots on Calendar

Status: done

<!-- Note: Validation is optional. Run validate-create-story for quality check before dev-story. -->

## Story

As a MyNotes user,
I want my logged period days to appear as continuous crimson pill bars and my daily notes/check-ins to appear as up to 3 color-coded dots beneath each date,
so that I can read my cycle history and well-being patterns at a glance.

## Acceptance Criteria

1. **Given** `PeriodLogEntity` and `DailyEntryEntity` records exist in `AppDatabase`
   **When** `CalendarViewModel` loads the displayed month via reactive `LiveData`
   **Then** contiguous period logs (`gap <= 1` day, reconstructed by the domain UseCase) render as `20dp`-high solid `{colors.period-confirmed}` (`#B8324F` light / `#D9536F` dark) horizontal pill bars with `{rounded.full}` outer endpoints, `0px` inner corners, and clean week-boundary row breaks.
2. **And** bridged gap days (`gap == 1` day between logged period records) render in the calendar pill bar while underlying database records remain untouched (actual individual logs are preserved for the daily sheet).
3. **And** up to 3 `6dp` circular Category Status Dots (`4dp` gap) render centered horizontally beneath the period bar slot using deterministic priority:
   `Symptoms ({colors.dot-symptom} #D4833B amber) > Mood ({colors.dot-mood} #6E72B5 purple/blue) > Wellness/Energy/Sleep ({colors.dot-wellness} #4E8C6F green) > Freeform-only ({colors.dot-note} #8C847B neutral)`.
4. **And** when only freeform notes exist without check-in chips, a single neutral dot (`#8C847B` light / `#A69E95` dark) renders; when no chips and no freeform note exist, 0 dots render.
5. **And** the 7-column month grid renders smoothly at `60fps` with zero view allocations during fast scroll/recycling (using fixed dot views in the item layout).
6. **And** each populated calendar cell provides a clear, localized TalkBack description incorporating date, today status, period flow intensity (e.g., `"Period active, Medium flow"`), and logged note categories (e.g., `"Wellness and symptom notes logged."` or `"Tuesday, November 3, 2026. Period active, Medium flow. Wellness and symptom notes logged."`).
7. **And** RTL locales correctly mirror pill bar start and end corner rounding so that start endpoints remain visually on the start of the span and end endpoints remain on the conclusion.

## Tasks / Subtasks

- [x] Task 1: Domain Models, Repositories & Data Implementations (AC: #1, #2, #3)
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/model/FlowIntensity.kt`:
    - Enum: `SPOTTING`, `LIGHT`, `MEDIUM`, `HEAVY`
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/model/PeriodLog.kt`:
    - `val id: Long = 0`
    - `val date: LocalDate`
    - `val flowIntensity: FlowIntensity`
    - `val isConfirmed: Boolean = true`
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/model/DailyEntry.kt`:
    - `val date: LocalDate`
    - `val mood: String?`
    - `val energyLevel: String?`
    - `val sleepQuality: String?`
    - `val symptoms: List<String> = emptyList()`
    - `val freeformNote: String?`
    - `val updatedAt: Long`
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/model/PeriodSpan.kt`:
    - `val startDate: LocalDate`
    - `val endDate: LocalDate`
    - `val isConfirmed: Boolean = true`
    - `fun contains(date: LocalDate): Boolean = !date.isBefore(startDate) && !date.isAfter(endDate)`
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/repository/PeriodRepository.kt`:
    - `fun getLogsByDateRange(startDate: LocalDate, endDate: LocalDate): List<PeriodLog>`
    - `fun getAllLogs(): List<PeriodLog>`
    - `fun getLogByDate(date: LocalDate): PeriodLog?`
    - `fun upsertLog(log: PeriodLog): Long`
    - `fun deleteLogByDate(date: LocalDate)`
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/repository/DailyEntryRepository.kt`:
    - `fun getEntriesByDateRange(startDate: LocalDate, endDate: LocalDate): List<DailyEntry>`
    - `fun getEntryByDate(date: LocalDate): DailyEntry?`
    - `fun upsertEntry(entry: DailyEntry)`
    - `fun deleteEntryByDate(date: LocalDate)`
  - [x] Create `app/src/main/java/com/example/myfoodtracker/data/repository/PeriodRepositoryImpl.kt`:
    - Injects `PeriodLogDao`.
    - Implements `PeriodRepository` with entity <-> domain model mappings (`PeriodLogEntity` <-> `PeriodLog`).
  - [x] Create `app/src/main/java/com/example/myfoodtracker/data/repository/DailyEntryRepositoryImpl.kt`:
    - Injects `DailyEntryDao`.
    - Implements `DailyEntryRepository` with entity <-> domain model mappings (`DailyEntryEntity` <-> `DailyEntry`).
  - [x] Register `PeriodRepository` and `DailyEntryRepository` in `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt`.
  - [x] Create unit tests in `app/src/test/java/com/example/myfoodtracker/data/repository/PeriodRepositoryImplTest.kt` and `DailyEntryRepositoryImplTest.kt`.

- [x] Task 2: Domain UseCase for Span Reconstruction, Dot Priority & Calendar Month Loading (AC: #1, #2, #3, #4, #6, #7)
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/usecase/GetCalendarMonthUseCase.kt`:
    - Injects `PeriodRepository`, `DailyEntryRepository`.
    - `operator fun invoke(yearMonth: YearMonth, locale: Locale = Locale.getDefault(), today: LocalDate = LocalDate.now()): CalendarMonth`
    - Computes 7-column grid days using `CalendarMonthHelper.buildMonthDays(yearMonth, locale, today)`.
    - Date range bounds: `gridStartDate = days.first().date`, `gridEndDate = days.last().date`.
    - Queries period logs for window `gridStartDate.minusDays(14)` to `gridEndDate.plusDays(14)` to reconstruct spans crossing month grid edges accurately.
    - Contiguous span reconstruction algorithm:
      - Sort logs by `date ASC`.
      - Group logs where `ChronoUnit.DAYS.between(previous.date, current.date) - 1 <= 1`.
      - Build `PeriodSpan(startDate = group.first().date, endDate = group.last().date, isConfirmed = true)`.
    - Queries daily entries for `gridStartDate` to `gridEndDate`.
    - For each day in the month grid:
      - Check if `date` falls inside any `PeriodSpan`:
        - If yes: determine `PeriodPillUiModel(isStart = (date == span.startDate), isEnd = (date == span.endDate), isConfirmed = span.isConfirmed)`.
        - Note: inner corners are `0px`; week boundary breaks (column 0 or 6) maintain square edges if the span continues across the boundary.
      - Compute status dots list (max 3) deterministically:
        - `Symptoms` (`dot_symptom` #D4833B) if `symptoms.isNotEmpty()`.
        - `Mood` (`dot_mood` #6E72B5) if `!mood.isNullOrBlank()`.
        - `Wellness` (`dot_wellness` #4E8C6F) if `!energyLevel.isNullOrBlank() || !sleepQuality.isNullOrBlank()`.
        - If no chips are logged, but `!freeformNote.isNullOrBlank()`: add `Note` (`dot_note` #8C847B).
        - Take at most 3 dots.
      - Build accessible `contentDescription` combining:
        - Base date description (`"Tuesday, November 3, 2026"` + `" Today."` if `isToday`).
        - Period status: if period active on this date, append `" Period active, {flow} flow."` (or `" Period active."` if bridged gap day).
        - Logged categories: e.g. `" Wellness and symptom notes logged."` or `" Journal note logged."`.
  - [x] Register `factory { GetCalendarMonthUseCase(get(), get()) }` in `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt`.
  - [x] Create unit tests in `app/src/test/java/com/example/myfoodtracker/domain/usecase/GetCalendarMonthUseCaseTest.kt`:
    - Tests 1-day isolated period span (`isStart = true, isEnd = true`).
    - Tests multi-day contiguous span (`5 days`: day 1 isStart=true/isEnd=false, days 2..4 isStart=false/isEnd=false, day 5 isStart=false/isEnd=true).
    - Tests 1-day bridged gap (logged days 1, 2, 4, 5 with day 3 unlogged -> reconstructed span 1..5).
    - Tests 2-day unbridged gap (logged days 1, 2 and 5, 6 with days 3, 4 unlogged -> two separate spans 1..2 and 5..6).
    - Tests status dots priority: symptoms > mood > wellness > note (caps at 3).
    - Tests freeform-only note produces single neutral dot.
    - Tests TalkBack content description formatting for all states.

- [x] Task 3: UI Models, Drawables & Layout Updates (AC: #1, #3, #5, #7)
  - [x] Create `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/model/PeriodPillUiModel.kt`:
    - `val isStart: Boolean`
    - `val isEnd: Boolean`
    - `val isConfirmed: Boolean = true`
  - [x] Create `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/model/StatusDotType.kt`:
    - Enum: `SYMPTOM` (R.color.dot_symptom), `MOOD` (R.color.dot_mood), `WELLNESS` (R.color.dot_wellness), `NOTE` (R.color.dot_note)
  - [x] Update `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/model/CalendarDay.kt`:
    - Add `val periodPill: PeriodPillUiModel? = null`
    - Add `val statusDots: List<StatusDotType> = emptyList()`
  - [x] Create `app/src/main/res/drawable/bg_status_dot.xml`:
    - Oval shape, `6dp` x `6dp`, default `@color/dot_note` with tint support.
  - [x] Update `app/src/main/res/layout/item_calendar_day.xml`:
    - Inside `period_pill_container` (`20dp` height): add `View` (`@+id/view_period_pill`, `match_parent` x `match_parent`).
    - Inside `status_dots_container` (`LinearLayout`, horizontal, center gravity): add 3 fixed `View` elements:
      - `@+id/dot_1`: `6dp` x `6dp`, background `@drawable/bg_status_dot`.
      - `@+id/dot_2`: `6dp` x `6dp`, `marginStart="4dp"`, background `@drawable/bg_status_dot`.
      - `@+id/dot_3`: `6dp` x `6dp`, `marginStart="4dp"`, background `@drawable/bg_status_dot`.
    - Zero dynamic views added during recycling for 60fps performance.
  - [x] Add strings in `app/src/main/res/values/strings.xml`:
    - `cd_period_active`: `"Period active"`
    - `cd_period_active_flow`: `"Period active, %1$s flow"`
    - `cd_notes_logged`: `"%1$s logged"`
    - `flow_spotting`: `"Spotting"`
    - `flow_light`: `"Light"`
    - `flow_medium`: `"Medium"`
    - `flow_heavy`: `"Heavy"`

- [x] Task 4: Adapter & ViewModel Integration (AC: #1, #3, #5, #6, #7)
  - [x] Create `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/PeriodPillDrawableHelper.kt`:
    - Helper to construct a `GradientDrawable` for the period pill:
      - Height: `20dp`.
      - Color: `@color/period_confirmed`.
      - Outer radius: `10dp` (`rounded.full`), inner radius: `0dp`.
      - Handles LTR vs RTL (`isLayoutRtl`):
        - In LTR: Start is left, End is right.
        - In RTL: Start is right, End is left.
      - Returns configured `GradientDrawable` for the day's `PeriodPillUiModel`.
  - [x] Update `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarDayAdapter.kt`:
    - Bind `view_period_pill`:
      - If `day.periodPill != null`: set visible, apply `PeriodPillDrawableHelper.getPillDrawable(...)`.
      - Else: set `View.INVISIBLE`.
    - Bind `dot_1`, `dot_2`, `dot_3`:
      - For index `0..2`:
        - If `index < day.statusDots.size`: set visible, set background tint to `statusDots[index].colorRes`.
        - Else: set `View.GONE`.
    - Bind `contentDescription` from `day.contentDescription`.
  - [x] Update `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/CalendarViewModel.kt`:
    - Inject `GetCalendarMonthUseCase`.
    - In `uiState`: load `monthData` using `getCalendarMonthUseCase(yearMonth, currentLocale)`.
    - Expose `fun getMonthData(yearMonth: YearMonth): CalendarMonth` for `CalendarPagerAdapter` to query during page binding.
    - Provide `fun refreshMonthData()` to re-query the current month when data changes.
  - [x] Update `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarPagerAdapter.kt`:
    - Inject or pass provider `getMonthDays: (YearMonth) -> List<CalendarDay>` into `CalendarPagerAdapter`.
    - In `MonthPageViewHolder.bind(yearMonth)`: invoke `getMonthDays(yearMonth)` so each page displays populated period pills and status dots.
  - [x] Update `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarFragment.kt`:
    - Pass `calendarViewModel::getMonthDays` into `CalendarPagerAdapter`.
    - Observe `calendarViewModel.uiState` and notify adapter if data changes.

- [x] Task 5: Automated Verification & Unit Tests (AC: #1..#7)
  - [x] Verify `CalendarViewModelTest.kt` passes with updated `GetCalendarMonthUseCase` mock.
  - [x] Run `./gradlew testDebugUnitTest` to verify all domain, data, and presentation unit tests pass.
  - [x] Run `./gradlew compileDebugSources`, `./gradlew :app:assembleDebug`, and `./gradlew :app:assembleDebugAndroidTest`.

### Review Findings

- [x] [Review][Patch] Refactor `GetCalendarMonthUseCase` to return pure domain models (removing `presentation/` and Android `R` imports) and map to UI models in `CalendarViewModel` [GetCalendarMonthUseCase.kt:9]
- [x] [Review][Patch] RTL period pill corners render backwards on initial bind because `binding.root.layoutDirection` is read before view attachment [CalendarDayAdapter.kt:60]
- [x] [Review][Patch] Period pill bars have an `8dp` horizontal gap between adjacent cells (`2dp` cell `paddingHorizontal` + `4dp` `GridSpacingItemDecoration` column spacing) instead of `0px` flush connections [item_calendar_day.xml:11]
- [x] [Review][Patch] Hardcoded English TalkBack descriptions break localization and leave 8 new `strings.xml` resources unused [GetCalendarMonthUseCase.kt:139]
- [x] [Review][Patch] Unconfirmed `PeriodLog` records (`isConfirmed = false`) are not filtered out and are hardcoded as `isConfirmed = true` spans [GetCalendarMonthUseCase.kt:86]
- [x] [Review][Patch] `MonthPageViewHolder.bind` calls `dayAdapter.submitList(null)` before `submitList(...)`, defeating `DiffUtil` and causing full-grid rebinds/focus loss [CalendarPagerAdapter.kt:70]
- [x] [Review][Patch] Duplicate synchronous DB queries run twice per month transition (once in `CalendarViewModel.uiState` and again in `CalendarPagerAdapter.bind`) [CalendarViewModel.kt:37]
- [x] [Review][Patch] Adjacent cached `ViewPager2` pages remain stale after `refreshMonthData()`/`refreshLocale()`, and `refreshMonthData()` is never called on resume (stale "Today" across midnight) [CalendarFragment.kt:119]
- [x] [Review][Patch] `NestedScrollView` / `ConstraintLayout` `0dp` height chain clips 6-row months in landscape or large font-scale accessibility modes [fragment_calendar.xml:17]
- [x] [Review][Patch] Blank-only strings in `DailyEntry.symptoms` trigger a `SYMPTOM` status dot and TalkBack announcement [GetCalendarMonthUseCase.kt:124]
- [x] [Review][Defer] Month navigation chevrons (`ic_chevron_left`, `ic_chevron_right`) lack `android:autoMirrored="true"` and point inward in RTL locales [fragment_calendar.xml:34] вЂ” deferred, pre-existing
- [x] [Review][Defer] Empty-state prompt card (`card_empty_prompt`) remains permanently visible even when period/note data exists [fragment_calendar.xml:183] вЂ” deferred, pre-existing
- [x] [Review][Defer] Unguarded `LocalDate.parse` and `OnConflictStrategy.REPLACE` PK regeneration in period/daily-entry repositories (reachable in Stories 3.3 / 5.1) [PeriodRepositoryImpl.kt:24] вЂ” deferred, pre-existing
- [x] [Review][Defer] Process death across a month boundary shifts restored month due to unpersisted `anchorYearMonth` vs `ViewPager2` saved position [CalendarViewModel.kt:21] вЂ” deferred, pre-existing

## Dev Notes

### Why This Story Exists (Root Cause & Goals)
- In Story 3.1, the 7-column monthly calendar grid infrastructure was established with `ViewPager2` swipe navigation, chevrons, localized weekday headers, and empty cell placeholders.
- This story brings the calendar to life with its two core visual signals:
  1. **Continuous Confirmed Period Pill Bars**: Horizontal crimson bars (`20dp` height) spanning contiguous period days, bridging 1-day gaps, breaking cleanly at week boundaries, with `{rounded.full}` outer ends and `0px` inner corners.
  2. **Category Status Dots**: Up to 3 compact (`6dp`) color-coded dots beneath the pill bar slot representing symptoms (amber), mood (purple/blue), wellness/energy/sleep (green), and notes (neutral).
- This delivers the primary visual feedback of MyNotes, enabling users to read their cycle history and well-being patterns at a glance without visual clutter.

### Architecture Compliance & Guardrails
- **AD-1 (Clean Architecture & Layer Decoupling):**
  - Domain models (`PeriodLog`, `DailyEntry`, `PeriodSpan`, `FlowIntensity`) are pure Kotlin classes in `domain/model/` with zero Android/Room dependencies.
  - Repository interfaces (`PeriodRepository`, `DailyEntryRepository`) live in `domain/repository/`.
  - Concrete repository implementations (`PeriodRepositoryImpl`, `DailyEntryRepositoryImpl`) live in `data/repository/` and delegate directly to Room DAOs (`PeriodLogDao`, `DailyEntryDao`).
  - Presentation models (`CalendarDay`, `PeriodPillUiModel`, `StatusDotType`) live in `presentation/ui/calendar/model/`.
- **AD-5 (View Binding Lifecycle Safety):**
  - In `CalendarFragment`, keep `_binding = null` cleanup in `onDestroyView()`.
  - All LiveData observed with `viewLifecycleOwner`.
- **AD-6 (Centralized Koin DI):**
  - Register all new dependencies in `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt`:
    - `single<PeriodRepository> { PeriodRepositoryImpl(get()) }`
    - `single<DailyEntryRepository> { DailyEntryRepositoryImpl(get()) }`
    - `factory { GetCalendarMonthUseCase(get(), get()) }`
    - Update `viewModel { CalendarViewModel(get()) }`
- **AD-10 (Nutrition Isolation):**
  - Zero touches to Nutrition code (`DashboardFragment`, `DashboardViewModel`, `MealRepository`, `WaterRepository`, etc.).
  - Nutrition colors (`#1B4D3E`, `#0288D1`) must remain completely absent from the Calendar/Notes UI.
- **AD-11 (Single Cycle Prediction UseCase & Logic Centralization):**
  - Contiguous `PeriodSpan` reconstruction (`gap <= 1` day; bridged gap days render in the calendar pill while actual rows in `period_logs` remain unaltered) MUST live in `domain/usecase/` (`GetCalendarMonthUseCase`), never duplicated in ViewModels, Fragments, or DAOs.
  - Status dot priority (`Symptoms > Mood > Wellness > Note`, max 3) must be strictly enforced in the domain usecase.

### Existing Files to Touch

1. `app/src/main/res/layout/item_calendar_day.xml` (**UPDATE**):
   - **Current state**: Has `tv_day_number`, empty `period_pill_container` (`20dp` height), and empty `status_dots_container` (`LinearLayout`).
   - **What this story changes**: Add `View` (`@+id/view_period_pill`) inside `period_pill_container`. Add 3 static `View` items (`@+id/dot_1`, `@+id/dot_2`, `@+id/dot_3`) inside `status_dots_container` with `4dp` gap.
   - **What must be preserved**: Root ConstraintLayout bounds, min-height `48dp`, clickable/focusable properties, `bg_calendar_day_selector` foreground ripple, today highlight background.
2. `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/model/CalendarDay.kt` (**UPDATE**):
   - **Current state**: Contains `date`, `dayNumber`, `isCurrentMonth`, `isToday`, `isSelected`, `contentDescription`.
   - **What this story changes**: Add `val periodPill: PeriodPillUiModel? = null` and `val statusDots: List<StatusDotType> = emptyList()`.
   - **What must be preserved**: Existing properties and `equals`/`hashCode` comparability for `DiffUtil`.
3. `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarDayAdapter.kt` (**UPDATE**):
   - **Current state**: Binds day numeral, today background, ink colors, and click listener.
   - **What this story changes**: Bind `view_period_pill` (visibility, corner radii from helper) and `dot_1..dot_3` (visibility, background tint color).
   - **What must be preserved**: Today border and inactive styling, click handling.
4. `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarPagerAdapter.kt` (**UPDATE**):
   - **Current state**: Calls `CalendarMonthHelper.buildMonthDays(yearMonth)` directly without DB data.
   - **What this story changes**: Receive `getMonthDays: (YearMonth) -> List<CalendarDay>` function from ViewModel and bind month days with period pills and status dots.
   - **What must be preserved**: ViewPager2 virtual infinite paging, `GridSpacingItemDecoration`, shared `RecycledViewPool`.
5. `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/CalendarViewModel.kt` (**UPDATE**):
   - **Current state**: Computes month header and weekday labels; `monthData.days` is empty.
   - **What this story changes**: Inject `GetCalendarMonthUseCase`. Populate `monthData` with complete days containing period pills and status dots. Expose `getMonthDays(yearMonth)`.
   - **What must be preserved**: Locale refresh, month navigation chevrons, min/max clamping, LiveData exposure.
6. `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarFragment.kt` (**UPDATE**):
   - **Current state**: Instantiates `CalendarPagerAdapter` and wires ViewPager2 with chevron navigation.
   - **What this story changes**: Pass `calendarViewModel::getMonthDays` to `CalendarPagerAdapter`. Observe `uiState` to refresh pager when data updates.
   - **What must be preserved**: Passcode auth gate check on launch, `onDestroyView()` adapter nullification.
7. `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt` (**UPDATE**):
   - **Current state**: Has Room DB builder with `dailyEntryDao` and `periodLogDao` registered.
   - **What this story changes**: Register `PeriodRepository`, `DailyEntryRepository`, `GetCalendarMonthUseCase`, and update `CalendarViewModel` declaration.
   - **What must be preserved**: All existing database, nutrition repository, and usecase registrations.
8. `app/src/main/res/values/strings.xml` (**UPDATE**):
   - **Current state**: Has calendar accessibility strings (`cd_prev_month`, `cd_next_month`, `cd_calendar_today`).
   - **What this story changes**: Add accessibility strings for period status and flow (`cd_period_active`, `cd_period_active_flow`, `cd_notes_logged`, `flow_spotting`, etc.).

### New Files to Create

1. `app/src/main/java/com/example/myfoodtracker/domain/model/FlowIntensity.kt`
2. `app/src/main/java/com/example/myfoodtracker/domain/model/PeriodLog.kt`
3. `app/src/main/java/com/example/myfoodtracker/domain/model/DailyEntry.kt`
4. `app/src/main/java/com/example/myfoodtracker/domain/model/PeriodSpan.kt`
5. `app/src/main/java/com/example/myfoodtracker/domain/repository/PeriodRepository.kt`
6. `app/src/main/java/com/example/myfoodtracker/domain/repository/DailyEntryRepository.kt`
7. `app/src/main/java/com/example/myfoodtracker/data/repository/PeriodRepositoryImpl.kt`
8. `app/src/main/java/com/example/myfoodtracker/data/repository/DailyEntryRepositoryImpl.kt`
9. `app/src/main/java/com/example/myfoodtracker/domain/usecase/GetCalendarMonthUseCase.kt`
10. `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/model/PeriodPillUiModel.kt`
11. `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/model/StatusDotType.kt`
12. `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/PeriodPillDrawableHelper.kt`
13. `app/src/main/res/drawable/bg_status_dot.xml`
14. `app/src/test/java/com/example/myfoodtracker/domain/usecase/GetCalendarMonthUseCaseTest.kt`
15. `app/src/test/java/com/example/myfoodtracker/data/repository/PeriodRepositoryImplTest.kt`
16. `app/src/test/java/com/example/myfoodtracker/data/repository/DailyEntryRepositoryImplTest.kt`

### Layout & Token Specifications
- **Period Confirmed Color**: `@color/period_confirmed` (`#B8324F` light / `#D9536F` dark).
- **Status Dot Colors**:
  - Symptoms: `@color/dot_symptom` (`#D4833B` light / `#E59F5E` dark).
  - Mood: `@color/dot_mood` (`#6E72B5` light / `#9397D6` dark).
  - Wellness/Sleep/Energy: `@color/dot_wellness` (`#4E8C6F` light / `#6DB391` dark).
  - Note: `@color/dot_note` (`#8C847B` light / `#A69E95` dark).
- **Pill Bar Geometry**:
  - Height: `20dp` (`@dimen/period_pill_height` or `20dp`).
  - Outer radius: `10dp` (`{rounded.full}` for 20dp height).
  - Inner corners: `0dp` (`0px` flush connection).
  - Week boundary breaks: flat `0dp` at column 6 (end of row) and column 0 (start of next row).
- **Status Dots Layout**:
  - Size: `6dp` x `6dp` circle (`{rounded.full}`).
  - Gap: `4dp` (`@dimen/calendar_cell_gap` or `4dp`).
  - Maximum: 3 dots centered horizontally beneath the period pill bar.

### Anti-Patterns to Avoid
- **DO NOT** create views dynamically inside `CalendarDayAdapter.onBindViewHolder` вЂ” use fixed views in `item_calendar_day.xml` with `View.VISIBLE` / `View.GONE` to prevent GC frame drops and preserve 60fps scrolling.
- **DO NOT** modify actual `period_logs` database rows when bridging 1-day gaps вЂ” reconstruction is purely a domain/presentation transformation.
- **DO NOT** query Room DAOs from Fragment, Adapter, or ViewModel directly вЂ” always route queries through Repository and UseCase.
- **DO NOT** use coroutines or `suspend` for local Room DB queries in MyNotes (`allowMainThreadQueries()` is active and synchronous queries are standard per `project-context.md`).
- **DO NOT** touch Nutrition components (`DashboardFragment`, `MealRepository`, etc.).

### Project Structure Notes
- Alignment with unified project structure:
  - `domain/model/` -> `PeriodLog.kt`, `DailyEntry.kt`, `PeriodSpan.kt`, `FlowIntensity.kt`
  - `domain/repository/` -> `PeriodRepository.kt`, `DailyEntryRepository.kt`
  - `data/repository/` -> `PeriodRepositoryImpl.kt`, `DailyEntryRepositoryImpl.kt`
  - `domain/usecase/` -> `GetCalendarMonthUseCase.kt`
  - `presentation/ui/calendar/model/` -> `PeriodPillUiModel.kt`, `StatusDotType.kt`
  - `presentation/ui/calendar/` -> `PeriodPillDrawableHelper.kt`

### References
- [Source: _bmad-output/initiative-mynotes/archive-v6/epics.md#Story 3.2]
- [Source: _bmad-output/initiative-mynotes/prd-MyFoodTracker-2026-10-31/prd-MyFoodTracker-2026-10-31.md#FR-2, FR-3]
- [Source: _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md#AD-11]
- [Source: _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md#Period & Rhythm Tokens, Category Status Dots]
- [Source: _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md#Calendar / Notes]
- [Source: _bmad-output/project-context.md#Technology Stack & Critical Implementation Rules]

## Dev Agent Record

### Agent Model Used

Gemini 4 Hydrogen (Medium)

### Debug Log References

### Completion Notes List

- Ultimate context engine analysis completed - comprehensive developer guide created.
- Implemented domain models (`FlowIntensity`, `PeriodLog`, `DailyEntry`, `PeriodSpan`), repository interfaces (`PeriodRepository`, `DailyEntryRepository`), and Room-backed implementations (`PeriodRepositoryImpl`, `DailyEntryRepositoryImpl`) registered in `AppModule.kt`.
- Implemented `GetCalendarMonthUseCase` with 14-day lookahead period span reconstruction (bridging `gap <= 1` day without mutating DB rows), deterministic status dot priority (`SYMPTOM > MOOD > WELLNESS > NOTE`, max 3), and TalkBack `contentDescription` generation.
- Added `PeriodPillUiModel`, `StatusDotType`, `bg_status_dot.xml`, fixed pill/dot views in `item_calendar_day.xml` (zero dynamic view allocations during scroll), and `PeriodPillDrawableHelper` with LTR/RTL corner rounding.
- Integrated `GetCalendarMonthUseCase` into `CalendarViewModel`, `CalendarPagerAdapter`, `CalendarDayAdapter`, and `CalendarFragment`.
- Verified with `.\gradlew.bat testDebugUnitTest compileDebugSources :app:assembleDebug :app:assembleDebugAndroidTest` (all passing).

### File List

- `_bmad-output/implementation-artifacts/3-2-confirmed-period-pill-bars-and-category-status-dots-on-calendar.md` (updated)
- `_bmad-output/initiative-mynotes/archive-v6/sprint-status.yaml` (updated)
- `app/src/main/java/com/example/myfoodtracker/domain/model/FlowIntensity.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/domain/model/PeriodLog.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/domain/model/DailyEntry.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/domain/model/PeriodSpan.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/domain/repository/PeriodRepository.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/domain/repository/DailyEntryRepository.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/data/repository/PeriodRepositoryImpl.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/data/repository/DailyEntryRepositoryImpl.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/domain/usecase/GetCalendarMonthUseCase.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/model/PeriodPillUiModel.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/model/StatusDotType.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/model/CalendarDay.kt` (updated)
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/PeriodPillDrawableHelper.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarDayAdapter.kt` (updated)
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarPagerAdapter.kt` (updated)
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarFragment.kt` (updated)
- `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/CalendarViewModel.kt` (updated)
- `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt` (updated)
- `app/src/main/res/drawable/bg_status_dot.xml` (new)
- `app/src/main/res/layout/item_calendar_day.xml` (updated)
- `app/src/main/res/values/strings.xml` (updated)
- `app/src/test/java/com/example/myfoodtracker/data/repository/PeriodRepositoryImplTest.kt` (new)
- `app/src/test/java/com/example/myfoodtracker/data/repository/DailyEntryRepositoryImplTest.kt` (new)
- `app/src/test/java/com/example/myfoodtracker/domain/usecase/GetCalendarMonthUseCaseTest.kt` (new)
- `app/src/test/java/com/example/myfoodtracker/presentation/ui/calendar/PeriodPillDrawableHelperTest.kt` (new)
- `app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/CalendarViewModelTest.kt` (updated)

### Change Log

- **2026-11-29**: Implemented Story 3.2 (Confirmed Period Pill Bars & Category Status Dots on Calendar) across domain, data, DI, and presentation layers; added unit tests and verified full build & unit test suite.
