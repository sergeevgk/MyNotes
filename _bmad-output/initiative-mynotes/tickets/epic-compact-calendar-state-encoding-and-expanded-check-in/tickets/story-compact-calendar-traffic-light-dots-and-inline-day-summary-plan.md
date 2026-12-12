---
title: 'Compact Calendar, Traffic-Light Dots & Inline Day Summary'
type: feature
ticket: '2'
created: '2026-12-11'
status: built
baseline_revision: '286b5b10bc3fadc26cd60a3cfa68cbf121edc1d6'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md
  - _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md
  - _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E07-REQ-08, E07-REQ-09, E07-REQ-10, E07-REQ-11, E07-REQ-12, E07-REQ-13, E07-REQ-14, E07-REQ-15, INV-1, INV-2, INV-3, INV-4

**Problem:** The monthly calendar grid currently stretches well past 40% of portrait screen height (`minHeight="360dp"` + `48dp` cells), renders generic category-colored dots that hide whether mood, energy, or symptoms were positive or negative, and forces opening `DailyEntryBottomSheet` on every day tap instead of letting users inspect a logged day inline.

**Approach:** Compact the calendar grid and cell metrics to fit within 40% of portrait viewport height, replace category dots with green-to-red Mood, Energy, and combined-Symptoms traffic-light dots (excluding `Feel good` from negative counts and omitting dots on empty days), and add a pre-selected inline day summary panel below the calendar showing Cycle Day, flow, badges, and note, with tap-to-inspect, tap-again-to-edit, and immediate add on empty or predicted-only days.

## Boundaries & Constraints

**Always:**
- **INV-1 (Room v5 Schema Compatibility):** Keep `AppDatabase` at `version = 5` with `exportSchema = true` and `BackupDatabaseUseCase` lockstep constants unchanged.
- **INV-2 (Pure Kotlin Domain):** Keep `domain/` free of `android.*` and `androidx.*` imports.
- **INV-3 (Portrait-Only & Frozen TalkBack):** Target portrait orientation only; keep existing `CalendarAccessibilityFormatter` working without adding new TalkBack prose or `announceForAccessibility` calls.
- **INV-4 (No Automated Emulator Runs):** Verify with `testDebugUnitTest`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest`; defer visual checks to manual device testing.
- Keep `dot_wellness`, `dot_mood`, and `dot_symptom` color tokens intact because `DailyEntryBottomSheet` chip selectors depend on them.

**Never:**
- Never change confirmed or projected period pill bar rendering (`PeriodPillDrawableHelper`, 0px horizontal grid spacing), rolling-average cycle prediction math (`PredictCyclesUseCase`), or bottom navigation tabs.
- Never add an explicit Edit button to the inline day summary panel (tapping the already-selected logged day is the sole edit trigger).
- Never add double-tap guards on synchronous Room reads/writes or redundant validation across layers.

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| E07-REQ-09 | Mood & Energy traffic-light dots | `DailyEntry` with mood `pleasant` / `neutral` / `swinging` / `unpleasant` and energy `high` / `low` | Mood dot maps green → yellow → orange → red; Energy dot maps green (`high`) or red (`low`) | Unrecognized/blank values omit that dot |
| E07-REQ-10 / E07-REQ-11 | Combined Symptoms dot & exclusions | Empty day (`entry == null`); note/mood only (0 symptoms); `feel_good` only; 1 Physical + 1 Digestive; 3 combined negative symptoms | Empty day emits 0 dots; 0 negative or `feel_good` only emits green; 1–2 negative emits yellow; >2 negative emits red | Blank symptom strings ignored |
| E07-REQ-12 | Cold open pre-selection & Cycle Day | Open `CalendarFragment` with prior confirmed period starting `d - 9` (or with no prior period) | Today is pre-selected; inline panel shows formatted date, `Cycle Day 10` (omitted if no prior confirmed period), flow, badges, and note | Empty today shows date + Cycle Day (if any) + subtle empty hint |
| E07-REQ-13 / E07-REQ-14 | Tap-to-inspect & tap-again-to-edit | Tap unselected logged day `d1`, then tap `d1` again | First tap selects `d1` and updates inline panel only; second tap opens `DailyEntryBottomSheet(d1)` | No error expected |
| E07-REQ-15 | Empty & predicted-only day tap | Tap a day with no `DailyEntry` and no confirmed `PeriodLog` (including predicted-only or bridged gap day) | Opens `DailyEntryBottomSheet` immediately on first tap without requiring a second tap | No error expected |

</frozen-after-approval>

## Code Map

- `app/src/main/java/com/example/mynotes/domain/model/StatusDotCategory.kt` -- Replace or pair with pure-Kotlin `StatusDotTone` (`GREEN`, `YELLOW`, `ORANGE`, `RED`).
- `app/src/main/java/com/example/mynotes/domain/model/CalendarDaySummary.kt` -- Add `hasLoggedData`, `cycleDay: Int?`, `mood`, `energyLevel`, `sleepQuality`, `symptoms`, `freeformNote`, and traffic-light `statusDots: List<StatusDotTone>`.
- `app/src/main/java/com/example/mynotes/domain/usecase/GetCalendarMonthUseCase.kt` -- Compute traffic-light dots (`computeStatusDots`), `hasLoggedData` (`logsByDate[cursor] != null || entry != null`), and 1-based `cycleDay` from `confirmedSpans`; add optional `includeDates: Set<LocalDate> = emptySet()` so empty selected dates get `cycleDay` in the same single `allLogs` query.
- `app/src/main/java/com/example/mynotes/presentation/ui/calendar/model/StatusDotType.kt` -- Map `StatusDotTone` 1:1 to new traffic-light color tokens (`dot_status_green`, `dot_status_yellow`, `dot_status_orange`, `dot_status_red`).
- `app/src/main/java/com/example/mynotes/presentation/ui/calendar/model/CalendarDay.kt` -- Reuse existing `isSelected: Boolean`, add `hasLoggedData`, `cycleDay`, and entry fields for inline summary rendering.
- `app/src/main/java/com/example/mynotes/presentation/viewmodel/CalendarUiState.kt` -- Add `selectedDate: LocalDate` and `selectedDaySummary: CalendarDay` (or dedicated `InlineDaySummaryUiModel`).
- `app/src/main/java/com/example/mynotes/presentation/viewmodel/CalendarViewModel.kt` -- Pre-select `todayProvider()`, apply `isSelected` over cached `CalendarMonth` without extra DB queries, add `onDayTapped(date): DayTapAction` (`SELECT_INLINE` vs `OPEN_SHEET`) and `onDailyEntrySaved(date)`.
- `app/src/main/java/com/example/mynotes/presentation/ui/calendar/CalendarDayAdapter.kt` -- Render selected-day highlight (`bg_calendar_day_selected`) distinctly from `isToday` and tint `dot1..dot3` with traffic-light colors; keep `PeriodPillDrawableHelper` and `CalendarAccessibilityFormatter` intact.
- `app/src/main/java/com/example/mynotes/presentation/ui/calendar/CalendarFragment.kt` -- Route day clicks through `calendarViewModel.onDayTapped(day.date)`, handle `EXTRA_SAVED_DATE` on `REQUEST_KEY_SAVED`, and bind the inline day summary panel (date via `DailyEntryDateFormatter`, Cycle Day, flow, badges, note).
- `app/src/main/res/layout/fragment_calendar.xml`, `item_calendar_day.xml`, `values/dimens.xml` -- Remove `vp_calendar_pager` `minHeight="360dp"`, compact cell height/padding/gaps to <=40% viewport height, and add the inline day summary card below `vp_calendar_pager`.
- `app/src/main/res/values/colors.xml`, `values-night/colors.xml`, `drawable/bg_calendar_day_selected.xml`, `values/strings.xml` -- Add light/dark traffic-light dot colors, selected-day cell background drawable, and inline summary strings (`cycle_day_format`, empty-day prompt).
- `app/src/test/java/com/example/mynotes/domain/usecase/GetCalendarMonthUseCaseTest.kt` & `app/src/test/java/com/example/mynotes/presentation/viewmodel/CalendarViewModelTest.kt` -- Update dot tests and add unit tests covering all I/O matrix cases.

## Tasks & Acceptance

**Execution:**
- [x] `app/src/main/java/com/example/mynotes/domain/model/StatusDotCategory.kt` & `CalendarDaySummary.kt` -- Define `StatusDotTone` (`GREEN`, `YELLOW`, `ORANGE`, `RED`) and extend `CalendarDaySummary` with `hasLoggedData`, `cycleDay`, entry fields (`mood`, `energyLevel`, `sleepQuality`, `symptoms`, `freeformNote`), and `statusDots: List<StatusDotTone>` -- Pure Kotlin domain model for E07-REQ-09..12 (INV-2).
- [x] `app/src/main/java/com/example/mynotes/domain/usecase/GetCalendarMonthUseCase.kt` -- Implement traffic-light `computeStatusDots(entry)` (Mood 4-step, Energy 2-step, Symptoms 0/1–2/>2 excluding `feel_good`; empty when `entry == null`), compute `hasLoggedData` and 1-based `cycleDay` from `confirmedSpans`, and support `includeDates` for empty selected dates without extra DB queries -- Core business logic for E07-REQ-09..12, E07-REQ-15.
- [x] `app/src/main/res/values/colors.xml`, `values-night/colors.xml`, `drawable/bg_calendar_day_selected.xml`, `values/dimens.xml`, `values/strings.xml` -- Add light/dark traffic-light dot tokens (`dot_status_green/yellow/orange/red`), selected-day background drawable, compact calendar dimens, and inline summary strings while keeping existing `dot_*` sheet colors untouched -- Visual tokens and resources for E07-REQ-08..12.
- [x] `app/src/main/java/com/example/mynotes/presentation/ui/calendar/model/StatusDotType.kt`, `CalendarDay.kt`, `presentation/viewmodel/CalendarUiState.kt`, `CalendarViewModel.kt` -- Wire `StatusDotType` to traffic-light tokens, pre-select today, expose `selectedDaySummary` in `CalendarUiState`, implement `onDayTapped(date)` (`SELECT_INLINE` / `OPEN_SHEET`) and `onDailyEntrySaved(date)`, and apply `isSelected` dynamically without invalidating `monthCache` -- State and tap-routing logic for E07-REQ-09..15.
- [x] `app/src/main/res/layout/item_calendar_day.xml`, `fragment_calendar.xml`, `CalendarDayAdapter.kt`, `CalendarFragment.kt` -- Compact the calendar grid (`<=40%` viewport height, remove `minHeight="360dp"`), render selected-day highlight and traffic-light dots in `CalendarDayAdapter`, and add + bind the inline day summary panel (date, Cycle Day, flow, mood/energy/symptom badges, freeform note, zero Edit button) in `CalendarFragment` -- UI delivery for E07-REQ-08..15 (INV-3).
- [x] `app/src/test/java/com/example/mynotes/domain/usecase/GetCalendarMonthUseCaseTest.kt` & `presentation/viewmodel/CalendarViewModelTest.kt` -- Update status dot assertions and add JVM unit tests for Mood/Energy/Symptoms traffic-light rules, `Feel good` exclusion, empty-day 0 dots, Cycle Day calculation, pre-selected today, tap-to-inspect, tap-again-to-edit, and immediate add on empty/predicted days -- Automated verification of all I/O matrix cases.

**Acceptance Criteria:**
- E07-REQ-08: WHEN `CalendarFragment` renders on a portrait phone, the month calendar grid shall occupy at most 40% of viewport height with compact cell rows and minimal bottom indicator padding.
- E07-REQ-09 / E07-REQ-10 / E07-REQ-11: WHEN a day has a logged `DailyEntry`, `CalendarDayAdapter` shall render green-to-red Mood, Energy, and combined Symptoms dots (excluding `Feel good` from negative counts), and SHALL omit all status dots on days with no `DailyEntry`.
- E07-REQ-12 / E07-REQ-13 / E07-REQ-14 / E07-REQ-15: WHEN `CalendarFragment` opens, today shall be pre-selected with its inline summary (Cycle Day, flow, badges, note) visible below the calendar; tapping an unselected logged day shall update the inline summary, tapping the already-selected logged day shall open `DailyEntryBottomSheet` as the sole edit trigger, and tapping an empty or predicted-only day shall open `DailyEntryBottomSheet` immediately.

## Implementation Notes

- Implemented all 6 tasks across domain (`StatusDotTone`, `CalendarDaySummary`, `GetCalendarMonthUseCase`), resources (`colors.xml`, `values-night/colors.xml`, `bg_calendar_day_selected.xml`, `dimens.xml`, `strings.xml`), presentation (`StatusDotType`, `CalendarDay`, `CalendarUiState`, `CalendarViewModel`, `CalendarDayAdapter`, `CalendarFragment`, `item_calendar_day.xml`, `fragment_calendar.xml`), and tests (`GetCalendarMonthUseCaseTest`, `CalendarViewModelTest`).
- Patched `CalendarFragment.createSummaryBadge` after `quick` review so `setTextAppearance` runs before `setTextColor(R.color.ink_primary)`.
- Verified all 55 calendar unit tests (13 `GetCalendarMonthUseCaseTest`, 16 `CalendarViewModelTest`, 26 `presentation.ui.calendar.*`), `:app:assembleDebug`, and `:app:assembleDebugAndroidTest` passing after patch. Room schema stays at v5; manual portrait device check in light and dark themes remains required per INV-4.

## Plan Change Log

## Review Triage Log

- **Pass 1 (`quick` lens):** `high: 0, medium: 1, low: 0, false: 0, maybe-false: 0`
  - `CalendarFragment.kt:285-286` (`createSummaryBadge`): **verdict:** `medium` | **route:** `patch` | **evidence:** Verified in diff lines 480–481 that `setTextColor(R.color.ink_primary)` is called before `setTextAppearance(TextAppearance_Material3_LabelMedium)`; Material `Chip.setTextAppearance` replaces the drawable's `TextAppearance` and overwrites the preceding `setTextColor`. Dispatched 2-line swap to the implementer.

## Design Notes

- **Dot ordering & empty-day semantics:** When `entry == null` (even on a confirmed-only or predicted-only period day), `computeStatusDots` returns `emptyList()`. When `entry != null`, emit up to 3 dots in fixed order: Mood (if logged: `pleasant`→`GREEN`, `neutral`→`YELLOW`, `swinging`→`ORANGE`, `unpleasant`→`RED`), Energy (if logged: `high`→`GREEN`, `low`→`RED`), and Symptoms (always emitted when `entry != null`: count non-blank symptoms excluding `DailyEntryOptions.SYMPTOM_FEEL_GOOD`; `0`→`GREEN`, `1..2`→`YELLOW`, `>2`→`RED`).
- **Compact grid height (`<=40%` viewport):** Remove `android:minHeight="360dp"` from `vp_calendar_pager`, reduce `calendar_cell_min_height` to `36dp`, `calendar_cell_gap` to `2dp`, `item_calendar_day` vertical padding to `2dp`, and `period_pill_container` height to `16dp` with `1dp` dot top margin. A 6-row month becomes `~226dp` (`~28%` of an `800dp` portrait viewport), leaving ample room for the inline day summary card.
- **Single-query `cycleDay` & cache preservation:** Pass `includeDates = setOf(selectedDate)` from `CalendarViewModel` to `GetCalendarMonthUseCase` so `cycleDay` is computed from the same `confirmedSpans` list without extra `getAllLogs()` calls (preserving `CalendarViewModelTest`'s `allLogsQueryCount == 1`). Apply `isSelected` on top of cached `CalendarMonth` copies when switching selection so tapping logged days triggers zero DB queries.
- **Inline summary badges:** Reuse existing string resources (`mood_*`, `energy_*`, `symptom_*`, `flow_*`) via a concise key-to-string-res map in `CalendarFragment` (same pattern as `DailyEntryBottomSheet`) rendered inside a compact `ChipGroup` (non-clickable/read-only chips) or flow wrap layout so badges never overflow horizontally.

## Verification

**Commands:**
- `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.mynotes.domain.usecase.GetCalendarMonthUseCaseTest" --tests "com.example.mynotes.presentation.viewmodel.CalendarViewModelTest" --tests "com.example.mynotes.presentation.ui.calendar.*"` (in `c:\Users\Xenae\Documents\source\repos\AndroidStudioProjects\MyNotes`) -- expected: exit code 0, all calendar unit tests pass.
- `.\gradlew.bat testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` (in `c:\Users\Xenae\Documents\source\repos\AndroidStudioProjects\MyNotes`) -- expected: exit code 0 (note any pre-existing unrelated rename failures in `BackupDatabaseUseCaseTest`/`ExportLogsUseCaseTest`/`SettingsViewModelTest` if still present).

**Manual checks (if no CLI):**
- Portrait physical device check (light & dark themes): verify month calendar grid occupies `<=40%` viewport height, Mood/Energy/Symptoms traffic-light dots match colors (`Pleasant`/`Neutral`/`Swinging`/`Unpleasant`, `High`/`Low`, `0`/`1–2`/`>2` symptoms with `Feel good` excluded, 0 dots on empty days), today is pre-selected with inline summary & Cycle Day, tapping another logged day updates inline panel without opening sheet, tapping selected logged day opens `DailyEntryBottomSheet` (no Edit button in panel), and tapping empty or predicted-only days opens `DailyEntryBottomSheet` immediately.
