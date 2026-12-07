---
ticket: 1
status: done
type: feature
baseline_revision: 8e9267462785172996a3c9f1ecc7da9469394e7d
---

# Story 3.1: Month Calendar Grid & Navigation

Status: done

<!-- Note: Validation is optional. Run validate-create-story for quality check before dev-story. -->

## Story

As a MyNotes user,
I want to see a calm, 7-column monthly calendar as my default landing screen and swipe or tap chevrons to browse months,
so that I can orient myself in time at a glance without clutter, streaks, or distractions.

## Acceptance Criteria

1. **Given** the user lands on the `Calendar / Notes` tab (`CalendarFragment`, `startDestination` when Passcode Lock is OFF or unlocked)
   **When** `CalendarFragment` renders
   **Then** it displays a 7-column monthly grid (Monday or Sunday start per device locale) with `4dp` cell gutters, `8dp` outer horizontal padding, `>= 48dp` touch height per cell, and today highlighted with `{colors.surface-subtle}` (`#F3EFEA` light / `#2B2723` dark) fill and a `1.5dp` `{colors.ink-primary}` (`#1E1B18` light / `#F3EFEA` dark) ring/outline around the cell or date numeral.
2. **And** the month/year header displays the formatted month and year (e.g., "November 2026" via `DateTimeFormatter.ofPattern("LLLL yyyy", Locale.getDefault())`), previous and next chevron buttons (`ImageButton` with `>= 48dp` touch targets and accessible content descriptions), and supports horizontal swipe pagination (`ViewPager2` or swipeable snap `RecyclerView`) between months.
3. **And** when no history is logged, the calendar shows clean empty cells with the calm microcopy `"Tap any day to add a note or log your cycle."` (`@string/calendar_empty_prompt`) displayed in a banner/footer card (zero streak badges, ads, guilt-inducing nudges, or fertility prompts).
4. **And** on tablet and foldable screens (`sw600dp`), the calendar grid is constrained to a centered `640dp` max-width column with `24dp` outer margins, and all text elements support up to 200% system font scaling without text clipping or layout overflow.
5. **And** calendar state (active displayed `YearMonth`) is preserved across configuration changes (rotation) and bottom-navigation tab switching via `CalendarViewModel`.

## Tasks / Subtasks

- [x] Task 1: Create Calendar Grid Models, Month Calculation Helper & Unit Tests (AC: #1, #2)
  - [x] Create `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/model/CalendarDay.kt`:
    - `val date: LocalDate`
    - `val dayNumber: String` (e.g. `"15"`, tabular `tnum`)
    - `val isCurrentMonth: Boolean` (true if day belongs to the displayed month, false if leading/trailing filler)
    - `val isToday: Boolean` (true if `date == LocalDate.now()`)
    - `val isSelected: Boolean = false`
    - `val contentDescription: String` (e.g., `"Sunday, November 15, 2026. Today."`)
  - [x] Create `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/model/CalendarMonth.kt`:
    - `val yearMonth: YearMonth`
    - `val headerTitle: String` (e.g. `"November 2026"`)
    - `val weekdayHeaders: List<String>` (7 localized single or short letters based on `Locale.getDefault()`, e.g. `["M", "T", "W", "T", "F", "S", "S"]` or `["S", "M", "T", "W", "T", "F", "S"]`)
    - `val days: List<CalendarDay>` (complete rows of 7 columns, 28 to 42 items depending on month layout)
  - [x] Create `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarMonthHelper.kt`:
    - Pure Kotlin object/helper:
      - `fun getFirstDayOfWeek(locale: Locale = Locale.getDefault()): DayOfWeek = WeekFields.of(locale).firstDayOfWeek`
      - `fun getWeekdayHeaders(locale: Locale = Locale.getDefault()): List<String>` (extracts localized 1-letter or short weekday symbols starting from `firstDayOfWeek`)
      - `fun buildMonthDays(yearMonth: YearMonth, locale: Locale = Locale.getDefault(), today: LocalDate = LocalDate.now()): List<CalendarDay>`:
        - Calculates leading offset: `(firstDayOfMonth.dayOfWeek.value - firstDayOfWeek.value + 7) % 7`.
        - Fills leading days from previous month with `isCurrentMonth = false`.
        - Fills current month days (1..lengthOfMonth) with `isCurrentMonth = true`, `isToday = (date == today)`.
        - Calculates trailing days to complete the final 7-day row with `isCurrentMonth = false`.
        - Formats accessibility `contentDescription` for each day (e.g., `date.format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", locale))` plus `" Today."` if `isToday`).
  - [x] Create `app/src/test/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarMonthHelperTest.kt`:
    - Tests Monday-first locales (e.g., `Locale.GERMANY`) vs Sunday-first locales (e.g., `Locale.US`).
    - Tests 28-day February in non-leap year (4 rows), 31-day months spanning 6 rows, leap year February.
    - Tests today detection and content descriptions.

- [x] Task 2: Create `CalendarViewModel`, UI State & Unit Tests (AC: #1, #2, #5)
  - [x] Create `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/CalendarViewModel.kt`:
    - Holds `displayedYearMonth: MutableLiveData<YearMonth>` (defaults to `YearMonth.now()`).
    - Exposes `uiState: LiveData<CalendarUiState>` containing:
      - `val currentYearMonth: YearMonth`
      - `val monthHeaderTitle: String`
      - `val weekdayHeaders: List<String>`
      - `val monthData: CalendarMonth`
      - `val canNavigatePrev: Boolean = true`
      - `val canNavigateNext: Boolean = true`
    - Functions:
      - `navigateToPreviousMonth()`: decrements `displayedYearMonth` by 1 month.
      - `navigateToNextMonth()`: increments `displayedYearMonth` by 1 month.
      - `setYearMonth(yearMonth: YearMonth)`: sets specific month (e.g. from swipe).
      - `selectDay(day: CalendarDay)`: records selected date (stub for opening sheet in Story 3.3).
  - [x] Register `viewModel { CalendarViewModel() }` in `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt`.
  - [x] Create `app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/CalendarViewModelTest.kt`:
    - Uses `InstantTaskExecutorRule`.
    - Tests initial state is current `YearMonth`.
    - Tests `navigateToPreviousMonth()` and `navigateToNextMonth()`.
    - Tests state persistence on re-initialization.

- [x] Task 3: Drawables, Color Selectors & Dimens Resources (AC: #1, #2, #4)
  - [x] In `app/src/main/res/values/dimens.xml`, add:
    - `calendar_cell_gap = 4dp`
    - `calendar_padding_horizontal = 8dp`
    - `calendar_cell_min_height = 48dp`
    - `calendar_max_width = 640dp`
    - `calendar_margin_tablet = 24dp`
  - [x] Create `app/src/main/res/values-sw600dp/dimens.xml`:
    - Override `calendar_padding_horizontal = 24dp`
    - Add tablet-specific dimension overrides as needed.
  - [x] In `app/src/main/res/values/strings.xml`, add:
    - `<string name="cd_prev_month">Previous month</string>`
    - `<string name="cd_next_month">Next month</string>`
    - `<string name="cd_calendar_today">%1$s, Today</string>`
  - [x] Create `app/src/main/res/drawable/bg_calendar_day_today.xml`:
    - Shape: rectangle with `8dp` corners (`@dimen/radius_card_small`).
    - Fill: `@color/surface_subtle` (`#F3EFEA`).
    - Stroke: `1.5dp` `@color/ink_primary` (`#1E1B18`).
  - [x] Create `app/src/main/res/drawable/bg_calendar_day_selector.xml`:
    - Ripple drawable with bounded ripple over `@color/surface_base` (or transparent) with `8dp` rounded corners.
  - [x] Create `app/src/main/res/drawable/bg_calendar_day_inactive.xml`:
    - Transparent background with `@color/ink_disabled` text color state.

- [x] Task 4: Layouts for Month ViewPager & 7-Column Day Grid (AC: #1, #2, #3, #4)
  - [x] Create `app/src/main/res/layout/item_calendar_day.xml`:
    - Root: `FrameLayout` or `ConstraintLayout` with `minHeight="48dp"`, clickable, focusable.
    - `TextView` (`@+id/tv_day_number`):
      - `14sp` (`BodyMedium`), centered, `fontFeatureSettings="tnum"`.
      - Color: `@color/ink_primary` when `isCurrentMonth == true`, `@color/ink_disabled` when `isCurrentMonth == false`.
    - Empty placeholder container for `20dp` period pill bar (`@+id/period_pill_container` - populated in Story 3.2).
    - Empty placeholder container for category status dots row (`@+id/status_dots_container` - populated in Story 3.2).
  - [x] Create `app/src/main/res/layout/item_calendar_month_page.xml`:
    - `RecyclerView` (`@+id/rv_month_grid`):
      - 7-column `GridLayoutManager`.
      - `paddingStart="8dp"`, `paddingEnd="8dp"`.
      - `clipToPadding="false"`, nested scrolling disabled.
  - [x] Redesign `app/src/main/res/layout/fragment_calendar.xml`:
    - Root: `ConstraintLayout` with `@color/surface_base` background.
    - Constrained container for tablet/foldable centered max-width:
      - Uses `app:layout_constraintWidth_max="640dp"`, `app:layout_constraintStart_toStartOf="parent"`, `app:layout_constraintEnd_toEndOf="parent"`.
    - Header:
      - `ImageButton` (`@+id/btn_prev_month`): `48dp` x `48dp`, `@drawable/ic_chevron_left`, `@color/ink_primary` tint, background selectable item ripple, content description `@string/cd_prev_month`.
      - `TextView` (`@+id/tv_month_header`): `Headline Small` (`24sp`, medium) or `Title Medium` (`16sp`, semi-bold), `@color/ink_primary`, `fontFeatureSettings="tnum"`, centered between chevrons.
      - `ImageButton` (`@+id/btn_next_month`): `48dp` x `48dp`, `@drawable/ic_chevron_right`, `@color/ink_primary` tint, background selectable item ripple, content description `@string/cd_next_month`.
    - Weekday labels row:
      - 7 horizontal `TextView` items (`M`, `T`, `W`, `T`, `F`, `S`, `S` or Sunday start) styled with `Label Small` (`12sp`, medium, `tnum`), `@color/ink_secondary`, gravity center.
    - Pager:
      - `androidx.viewpager2.widget.ViewPager2` (`@+id/vp_calendar_pager`):
        - Fills width, `layout_height="0dp"`, `app:layout_constraintTop_toBottomOf="@id/weekday_header_row"`, `app:layout_constraintBottom_toTopOf="@id/card_empty_prompt"`.
    - Empty Prompt Card:
      - `MaterialCardView` (`@+id/card_empty_prompt`):
        - `@color/surface_raised` background, `1dp` `@color/border_hairline` stroke, `12dp` rounded corners (`@dimen/radius_card_medium`).
        - `TextView` with `@string/calendar_empty_prompt` (`"Tap any day to add a note or log your cycle."`), `BodyMedium` `14sp`, `@color/ink_secondary`, centered, `padding="16dp"`.
        - `app:layout_constraintBottom_toBottomOf="parent"`, `layout_marginBottom="16dp"`.

- [x] Task 5: Implement Adapters & Wire `CalendarFragment` (AC: #1, #2, #3, #4, #5)
  - [x] Create `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarDayAdapter.kt`:
    - `ListAdapter<CalendarDay, CalendarDayAdapter.ViewHolder>` using `DiffUtil.ItemCallback`.
    - Binds day numeral, today highlight (`bg_calendar_day_today` when `day.isToday`), ink color (`ink_primary` vs `ink_disabled`), content description, and click callback `onDayClicked(day)`.
  - [x] Create `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarPagerAdapter.kt`:
    - Infinite or bounded virtual `RecyclerView.Adapter` for `ViewPager2`:
      - Uses a center baseline offset (e.g., `START_POSITION = 1200`, mapping position `i` to `baseYearMonth.plusMonths((i - START_POSITION).toLong())`) covering 100 years in past and 100 years in future.
      - Each page creates/binds `item_calendar_month_page.xml` with a 7-column `GridLayoutManager` and `CalendarDayAdapter`.
      - Exposes click listener for day clicks.
  - [x] Update `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarFragment.kt`:
    - Inject `CalendarViewModel by viewModel()`.
    - Keep session check (`sessionRepository.getActiveProfile() == null -> navigate to passcodeAuthFragment`).
    - Initialize `ViewPager2` with `CalendarPagerAdapter`, set current item to `START_POSITION`.
    - Wire `ViewPager2.OnPageChangeCallback` to update `viewModel.setYearMonth(...)` when swiped.
    - Wire `btn_prev_month.setOnClickListener` -> `vp_calendar_pager.currentItem -= 1`.
    - Wire `btn_next_month.setOnClickListener` -> `vp_calendar_pager.currentItem += 1`.
    - Observe `viewModel.uiState`:
      - Update `tv_month_header.text = state.monthHeaderTitle`.
      - Update weekday label texts from `state.weekdayHeaders`.
    - Nullify `_binding = null` and unregister page callbacks in `onDestroyView()`.

- [x] Task 6: Accessibility, Large Text Scaling & Automated Build Verification (AC: #1, #4)
  - [x] Verify day cells and navigation chevrons have `>= 48dp` touch targets.
  - [x] Verify layout renders cleanly at 200% font scaling without text clipping.
  - [x] Run `.\gradlew.bat compileDebugSources`, `.\gradlew.bat testDebugUnitTest`, `.\gradlew.bat assembleDebug`, and `.\gradlew.bat assembleDebugAndroidTest`.

### Review Findings

- [x] [Review][Patch] Month header clips/overlaps weekday row at 200% font scaling and non-scrolling layout clips calendar grid in landscape/large font [app/src/main/res/layout/fragment_calendar.xml:19-190]
- [x] [Review][Patch] Out-of-month leading/trailing filler cells render with active `isToday` border and fill [app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarDayAdapter.kt:48-52]
- [x] [Review][Patch] `@string/cd_calendar_today` is unused and `"Today."` + US date order are hardcoded in English inside `CalendarMonthHelper` [app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarMonthHelper.kt:19,61-62]
- [x] [Review][Patch] `ViewPager2` adapter is not cleared in `CalendarFragment.onDestroyView()` [app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarFragment.kt:122-128]
- [x] [Review][Patch] Device locale change across configuration change leaves `CalendarViewModel` weekday headers and month title out of sync with recreated grid [app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/CalendarViewModel.kt:22-32]
- [x] [Review][Patch] `GridSpacingItemDecoration` inverts horizontal column gaps in RTL locales [app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarPagerAdapter.kt:80-85]
- [x] [Review][Patch] TalkBack gaps: single-letter weekday headers lack full-name `contentDescription` and `tv_month_header` lacks `accessibilityLiveRegion="polite"` [app/src/main/res/layout/fragment_calendar.xml:33-152]
- [x] [Review][Patch] `CalendarViewModelTest` hardcodes English month assertions without pinning `Locale`, and `CalendarMonthHelperTest` has misleading test name (`February 2021` vs `2026`) [app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/CalendarViewModelTest.kt:47-68]
- [x] [Review][Patch] Unused `calendar_margin_tablet` dimen and `sw600dp` tablet `24dp` margin applied inside `640dp` container instead of as outer margins [app/src/main/res/layout/fragment_calendar.xml:9-17]
- [x] [Review][Patch] Encapsulate `displayedYearMonth` (`LiveData`), wire chevron clicks through `CalendarViewModel` with boundary disable state, and avoid duplicate month computation [app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/CalendarViewModel.kt:17-42]
- [x] [Review][Patch] Share `RecycledViewPool` across pager pages, prevent recycled-page DiffUtil flash, anchor `baseYearMonth` in ViewModel, and use `Long` arithmetic with bounds clamping in `positionForYearMonth` [app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarPagerAdapter.kt:18-65]
- [x] [Review][Patch] Declare explicit `androidx.viewpager2:viewpager2` dependency in `app/build.gradle.kts` instead of relying on Material's transitive dependency [app/build.gradle.kts:47-58]

## Dev Notes

### Why This Story Exists (Root Cause & Goals)
- In Story 2.2, a 3-tab bottom navigation architecture was created where `Calendar / Notes` (`calendarFragment`) became the top-level default landing tab of MyNotes. Currently `CalendarFragment` is an empty placeholder displaying a static prompt.
- This story implements the primary visual workspace of MyNotes: a calm, 7-column monthly calendar grid that lets users orient themselves across time, browse months via swipe or chevrons, and prepares the cell infrastructure for continuous period pill bars (Story 3.2), status dots (Story 3.2), and daily note entry (Story 3.3).

### Architecture Compliance & Guardrails
- **AD-1 (Clean Architecture):** `presentation` layer (`presentation/ui/calendar/`, `presentation/viewmodel/CalendarViewModel.kt`) contains zero references to Room entities or DAOs directly. UI data models (`CalendarDay`, `CalendarMonth`) reside in `presentation/ui/calendar/model/`.
- **AD-5 (View Binding Lifecycle Safety):** `CalendarFragment` MUST clear `_binding = null` in `onDestroyView()`. All `LiveData` must be observed using `viewLifecycleOwner`. `ViewPager2` callbacks must be safely unregistered in `onDestroyView()`.
- **AD-6 (Centralized Koin DI):** Register `CalendarViewModel` in `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt`.
- **AD-10 (Nutrition Isolation):** Zero changes to Nutrition code (`DashboardFragment`, `DashboardViewModel`, `MealRepository`, etc.). Keep Nutrition Bio-Green (`#1B4D3E`) and Water Blue (`#0288D1`) completely isolated from the Calendar tab.
- **AD-13 (Auth Gate & 3-Tab Bottom Nav):** `calendarFragment` is top-level. `MainActivity` displays the bottom navigation bar and top action bar on `calendarFragment`.

### Existing Files to Touch
1. `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarFragment.kt` (**UPDATE**):
   - Replace empty stub with `ViewPager2` month pager, header chevrons, weekday row, and `CalendarViewModel` observation.
2. `app/src/main/res/layout/fragment_calendar.xml` (**UPDATE**):
   - Replace placeholder `ConstraintLayout` with month header, previous/next chevrons, 7 weekday headers, `ViewPager2`, and empty history prompt card.
3. `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt` (**UPDATE**):
   - Register `viewModel { CalendarViewModel() }`.
4. `app/src/main/res/values/strings.xml` (**UPDATE**):
   - Add calendar accessibility strings (`cd_prev_month`, `cd_next_month`, `cd_calendar_today`).
5. `app/src/main/res/values/dimens.xml` (**UPDATE**):
   - Add calendar dimensions (`calendar_cell_gap`, `calendar_padding_horizontal`, `calendar_cell_min_height`, `calendar_max_width`, `calendar_margin_tablet`).

### New Files to Create
1. `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/model/CalendarDay.kt`
2. `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/model/CalendarMonth.kt`
3. `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarMonthHelper.kt`
4. `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarDayAdapter.kt`
5. `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarPagerAdapter.kt`
6. `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/CalendarViewModel.kt`
7. `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/CalendarUiState.kt`
8. `app/src/main/res/layout/item_calendar_day.xml`
9. `app/src/main/res/layout/item_calendar_month_page.xml`
10. `app/src/main/res/drawable/bg_calendar_day_today.xml`
11. `app/src/main/res/drawable/bg_calendar_day_selector.xml`
12. `app/src/main/res/values-sw600dp/dimens.xml`
13. `app/src/test/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarMonthHelperTest.kt`
14. `app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/CalendarViewModelTest.kt`

### Layout & Token Specifications
- **Surfaces**: Canvas base is `@color/surface_base` (`#FAF8F5`). Tonal card surfaces use `@color/surface_raised` (`#FFFFFF`).
- **Today Highlight**: Day cell filled with `@color/surface_subtle` (`#F3EFEA`) with a `1.5dp` `@color/ink_primary` (`#1E1B18`) stroke.
- **Inks**: Current month numbers use `@color/ink_primary` (`#1E1B18`). Out-of-month leading/trailing numbers use `@color/ink_disabled` (`#A9A198`). Weekday headers use `@color/ink_secondary` (`#6B635B`).
- **Touch Targets**: Chevrons and day cells must maintain at least `48dp` touch height/width (`@dimen/min_touch_target`).
- **Cell Gutters**: `4dp` between day cells (`@dimen/calendar_cell_gap`). Outer horizontal padding `8dp` (`@dimen/calendar_padding_horizontal`).
- **Tablet / Foldable (`sw600dp`)**: Constrain root content to `app:layout_constraintWidth_max="640dp"` with `24dp` outer margins.

### Anti-Patterns to Avoid
- **DO NOT** use third-party calendar libraries (e.g. Kizitonwose calendar or MaterialCalendarView) вЂ” keep dependencies clean and light with native `ViewPager2` + `RecyclerView` + `GridLayoutManager(context, 7)`.
- **DO NOT** hardcode Monday or Sunday as the first day of the week вЂ” use `WeekFields.of(Locale.getDefault()).firstDayOfWeek` so US users start on Sunday and European users start on Monday.
- **DO NOT** add ovulation, fertility windows, pregnancy tests, or streak counters to the calendar grid.
- **DO NOT** use neon colors or gradients; follow the calm, warm linen aesthetic.

## Dev Agent Record

### Agent Model Used

Gemini 4 Hydrogen (Medium)

### Debug Log References

- `.\gradlew.bat compileDebugSources testDebugUnitTest assembleDebug assembleDebugAndroidTest` вЂ” passed (exit code 0).

### Completion Notes List

- Implemented localized 7-column monthly calendar grid models (`CalendarDay`, `CalendarMonth`) and `CalendarMonthHelper` respecting `WeekFields.of(locale).firstDayOfWeek` and accessible day descriptions.
- Implemented `CalendarViewModel` and `CalendarUiState` with `LiveData` state persistence across configuration changes and tab switches, registered in `AppModule.kt`.
- Added calendar dimensions (`dimens.xml`, `values-sw600dp/dimens.xml`), accessibility strings (`strings.xml`), and day cell drawables (`bg_calendar_day_today.xml`, `bg_calendar_day_selector.xml`, `bg_calendar_day_inactive.xml`).
- Created `item_calendar_day.xml`, `item_calendar_month_page.xml`, and redesigned `fragment_calendar.xml` with `ViewPager2` swipe pagination, chevron navigation, `640dp` tablet max-width constraint, and calm empty prompt card.
- Wired `CalendarDayAdapter`, `CalendarPagerAdapter`, and `CalendarFragment` with proper `onDestroyView()` cleanup.
- Added unit tests in `CalendarMonthHelperTest.kt` and `CalendarViewModelTest.kt`.

### File List

- `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/model/CalendarDay.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/model/CalendarMonth.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarMonthHelper.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarDayAdapter.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarPagerAdapter.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarFragment.kt` (modified)
- `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/CalendarUiState.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/CalendarViewModel.kt` (new)
- `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt` (modified)
- `app/src/main/res/layout/fragment_calendar.xml` (modified)
- `app/src/main/res/layout/item_calendar_day.xml` (new)
- `app/src/main/res/layout/item_calendar_month_page.xml` (new)
- `app/src/main/res/drawable/bg_calendar_day_today.xml` (new)
- `app/src/main/res/drawable/bg_calendar_day_selector.xml` (new)
- `app/src/main/res/drawable/bg_calendar_day_inactive.xml` (new)
- `app/src/main/res/values/dimens.xml` (modified)
- `app/src/main/res/values-sw600dp/dimens.xml` (new)
- `app/src/main/res/values/strings.xml` (modified)
- `app/src/test/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarMonthHelperTest.kt` (new)
- `app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/CalendarViewModelTest.kt` (new)

### Change Log

- 2026-11-29: Implemented Story 3.1 Month Calendar Grid & Navigation (models, helper, ViewModel, resources, layouts, adapters, fragment wiring, and unit tests).
