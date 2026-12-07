---
ticket: 1
status: done
type: feature
baseline_revision: 4a4d57eb66dc607173f7e3e946048b5a67e6eb6d
---

# Story 4.1: Cycle Prediction Engine & Projected Pill Bars on Calendar

Status: done

<!-- Note: Validation is optional. Run validate-create-story for quality check before dev-story. -->

## Story

As a MyNotes user,
I want the app to project my upcoming period dates on the calendar using my baseline or rolling-average cycle history,
so that I can plan ahead for travel or daily life without confusing projections with confirmed history.

## Acceptance Criteria

1. **Given** at least 1 confirmed period span is logged in `AppDatabase` (`period_logs` with `isConfirmed = true`)
   **When** the single pure-Kotlin Cycle Prediction UseCase (`PredictCyclesUseCase`, governed by `AD-11`) computes upcoming cycle projections
   **Then** contiguous period span reconstruction (`gap <= 1` day) is centralized in one domain source of truth shared with `GetCalendarMonthUseCase` (never duplicated across ViewModels, Fragments, or DAOs).
2. **And** when `< 3` valid completed cycles exist (cold-start: 1 confirmed span with 0 completed cycles, 1вЂ“2 completed cycles, or `>= 3` total cycles where anomaly exclusion leaves `< 3` valid cycles), it projects upcoming periods using the configured baseline in `CyclePreferencesStore` (default `28` days cycle length, valid `18вЂ“60d`; default `5` days bleeding duration, valid `1вЂ“15d`).
3. **And** when `>= 3` valid completed cycles exist, it computes:
   - `PredictedCycleLength = round(mean(CycleLength))` over the last $N$ valid completed cycles ($3 \le N \le 6$), where `CycleLength[i] = daysBetween(Span[i].startDate, Span[i+1].startDate)`
   - `PredictedDuration = round(mean(BleedingDuration))` over those same $N$ cycles (clamped to `>= 1` day), where `BleedingDuration[i]` is the inclusive day length of `Span[i]`
   - `PredictedStart = LastPeriodStart + k * PredictedCycleLength` ($k = 1, 2, \dots$) covering up to the requested calendar grid horizon
   - Automatically tagging and excluding any completed cycle with `CycleLength < 18` days or `CycleLength > 60` days as an anomaly unless its start date is explicitly included in `CyclePreferencesStore`.
4. **And** when `0` confirmed period spans exist, zero projected spans are emitted (empty calendar shows no period bars). Confirmed period days always take precedence over projected period days if a projection ever overlaps a confirmed span.
5. **And** `CalendarFragment` (via `CalendarDayAdapter` and `PeriodPillDrawableHelper`) renders projected spans as `20dp`-high `{colors.period-predicted}` (`#F2D5DC` light / `#4A2530` dark, ~30% pastel) horizontal pill bars with a `1dp` dashed `{colors.period-predicted-border}` (`#C96B82` light / `#D97B93` dark) stroke, `{rounded.full}` (`10dp`) outer endpoints, `0px` inner corners (no vertical dashed seams between adjacent days of the same projected span), clean week-boundary breaks, and LTR/RTL mirroring.
6. **And** `CalendarAccessibilityFormatter` announces projected period days to TalkBack using localized string resource `"Projected period day"` (producing e.g. `"Tuesday, December 1, 2026. Projected period day."` or combining cleanly with logged note categories) instead of `"Period active"`.
7. **And** editing period logs in `DailyEntryBottomSheet` immediately recalculates and refreshes projected pill bars on the current and future months via `CalendarViewModel.refreshMonthData()`, while keeping `DailyEntryBottomSheet` bound strictly to actual `period_logs` rows (tapping a projected day opens the sheet with *"Period active today"* OFF).
8. **And** JVM unit tests in `testDebugUnitTest` thoroughly verify cold-start (0, 1, 2 cycles), custom baselines, 3вЂ“6 cycle rolling average (`N = 3, 4, 5, 6`, and `> 6` window truncation), half-up rounding, `< 18d` / `> 60d` anomaly exclusion (including exact boundary values `17`, `18`, `60`, `61`), explicit anomaly override inclusion, multi-month horizon projection, confirmed-over-projected precedence, `SharedPrefsCyclePreferencesStore`, `PeriodPillDrawableHelper` predicted insets/radii (LTR & RTL), `CalendarAccessibilityFormatter` projected-day TalkBack phrasing, and `CalendarViewModel` cache/refresh behavior.

## Tasks / Subtasks

- [x] Task 1: Pure-Kotlin Cycle Domain Models & `CyclePreferencesStore` Contract (AC: #1, #2, #3)
  - [x] Update `app/src/main/java/com/example/myfoodtracker/domain/model/PeriodSpan.kt`:
    - Add computed property `val durationDays: Int get() = ChronoUnit.DAYS.between(startDate, endDate).toInt() + 1`.
    - Keep `startDate`, `endDate`, `isConfirmed: Boolean = true`, and `contains(date)` backward-compatible.
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/model/CyclePrediction.kt` (pure Kotlin, zero Android/Room imports):
    - `object CycleDefaults`:
      - `DEFAULT_CYCLE_LENGTH_DAYS = 28`, `MIN_CYCLE_LENGTH_DAYS = 18`, `MAX_CYCLE_LENGTH_DAYS = 60`
      - `DEFAULT_PERIOD_DURATION_DAYS = 5`, `MIN_PERIOD_DURATION_DAYS = 1`, `MAX_PERIOD_DURATION_DAYS = 15`
      - `ANOMALY_MIN_DAYS = 18`, `ANOMALY_MAX_DAYS = 60`
      - `MIN_CYCLES_FOR_ADAPTIVE = 3`, `MAX_ROLLING_WINDOW_CYCLES = 6`
    - `data class CompletedCycle(val startDate: LocalDate, val endDate: LocalDate, val cycleLengthDays: Int, val bleedingDurationDays: Int, val isAnomaly: Boolean, val isIncludedInPrediction: Boolean)` (reusable directly by Story 4.2 Settings anomaly list!).
    - `data class CyclePrediction(val predictedCycleLengthDays: Int, val predictedBleedingDurationDays: Int, val usedAdaptiveAverage: Boolean, val validCyclesUsed: Int, val completedCycles: List<CompletedCycle>, val confirmedSpans: List<PeriodSpan>, val projectedSpans: List<PeriodSpan>)` with convenience `val nextProjectedSpan: PeriodSpan? get() = projectedSpans.firstOrNull()`.
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/repository/CyclePreferencesStore.kt` (pure Kotlin interface):
    - `fun getBaselineCycleLength(): Int`
    - `fun setBaselineCycleLength(days: Int)`
    - `fun getBaselinePeriodDuration(): Int`
    - `fun setBaselinePeriodDuration(days: Int)`
    - `fun getIncludedAnomalyStartDates(): Set<LocalDate>`
    - `fun setAnomalyIncluded(cycleStartDate: LocalDate, included: Boolean)`
    - `fun pruneStaleAnomalyOverrides(validCycleStartDates: Set<LocalDate>)`
  - [x] Create `app/src/main/java/com/example/myfoodtracker/data/local/SharedPrefsCyclePreferencesStore.kt`:
    - Implements `CyclePreferencesStore` using the shared `SharedPreferences` singleton (matching `SharedPrefsPasscodeLockStore` pattern).
    - Reads/writes `cycle_baseline_length_days` (default `28`, coerced into `18..60`), `cycle_baseline_period_duration_days` (default `5`, coerced into `1..15`), and `cycle_included_anomaly_dates` (`StringSet` of ISO-8601 `YYYY-MM-DD` strings).
    - Defensive copy of `getStringSet` before mutation (never mutate the returned `Set` directly); defensive `runCatching { LocalDate.parse(it) }.getOrNull()` on read; `.commit()` for immediate persistence.
    - `pruneStaleAnomalyOverrides(validCycleStartDates)` retains only dates present in `validCycleStartDates` (ready for Story 5.2 DB restore).
  - [x] Create unit tests in `app/src/test/java/com/example/myfoodtracker/data/local/SharedPrefsCyclePreferencesStoreTest.kt`.

- [x] Task 2: Single Pure-Kotlin `PredictCyclesUseCase` & `GetCalendarMonthUseCase` Integration (AC: #1, #2, #3, #4, #7)
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/usecase/PredictCyclesUseCase.kt` (pure Kotlin, zero Android/Room imports, single source of truth per `AD-11`):
    - Injects `PeriodRepository` and `CyclePreferencesStore`.
    - `operator fun invoke(horizonEndDate: LocalDate? = null): CyclePrediction`
    - Queries `periodRepository.getAllLogs()`, filters `it.isConfirmed`, and reconstructs confirmed `PeriodSpan`s via `reconstructPeriodSpans(logs)` (`gap <= 1` day).
    - Computes `completedCycles` for consecutive confirmed spans `i in 0 until (spans.size - 1)`:
      - `cycleLengthDays = ChronoUnit.DAYS.between(spans[i].startDate, spans[i + 1].startDate).toInt()`
      - `bleedingDurationDays = spans[i].durationDays`
      - `isAnomaly = cycleLengthDays < 18 || cycleLengthDays > 60`
      - `isIncludedInPrediction = !isAnomaly || includedAnomalyDates.contains(spans[i].startDate)`
    - Selects rolling window: `val validWindow = completedCycles.filter { it.isIncludedInPrediction }.takeLast(6)`.
    - Determines prediction parameters:
      - If `validWindow.size >= 3`:
        - `predictedCycleLength = validWindow.map { it.cycleLengthDays }.average().roundToInt().coerceAtLeast(1)`
        - `predictedDuration = validWindow.map { it.bleedingDurationDays }.average().roundToInt().coerceAtLeast(1)`
        - `usedAdaptiveAverage = true`
      - Else (cold-start):
        - `predictedCycleLength = cyclePreferencesStore.getBaselineCycleLength()`
        - `predictedDuration = cyclePreferencesStore.getBaselinePeriodDuration()`
        - `usedAdaptiveAverage = false`
    - Generates `projectedSpans`:
      - If `confirmedSpans.isEmpty()`: `emptyList()`.
      - Else: starting from `lastStart = confirmedSpans.last().startDate`, generate `k = 1, 2, ...` with `start = lastStart.plusDays(k.toLong() * predictedCycleLength)` and `end = start.plusDays((predictedDuration - 1).toLong())`, `isConfirmed = false`:
        - Always emit at least `k = 1` (the next predicted span).
        - If `horizonEndDate != null`, continue emitting while `start <= horizonEndDate` (with a safety cap e.g. `MAX_PROJECTED_CYCLES = 120` to prevent runaway loops if a user scrolls decades ahead).
    - Also expose `internal fun computeFromLogs(logs: List<PeriodLog>, horizonEndDate: LocalDate? = null): CyclePrediction` (or `internal fun reconstructPeriodSpans(logs: List<PeriodLog>): List<PeriodSpan>`) so `GetCalendarMonthUseCase` can reuse the exact same confirmed-span reconstruction + logs without querying `PeriodRepository` twice!
  - [x] Update `app/src/main/java/com/example/myfoodtracker/domain/usecase/GetCalendarMonthUseCase.kt`:
    - Inject `PeriodRepository`, `DailyEntryRepository`, and `PredictCyclesUseCase`.
    - Remove the duplicate `reconstructPeriodSpans` implementation from `GetCalendarMonthUseCase` (delegate to `predictCyclesUseCase` per `AD-11`!).
    - Fetch `allConfirmedLogs = periodRepository.getAllLogs().filter { it.isConfirmed }`, pass them to `predictCyclesUseCase.computeFromLogs(allConfirmedLogs, horizonEndDate = gridEndDate)` to obtain both `confirmedSpans` and `projectedSpans` in a single repository read!
    - For each `cursor` in `gridStartDate..gridEndDate`:
      - Check `confirmedSpans` FIRST; only if no confirmed span covers `cursor`, check `projectedSpans` (confirmed spans ALWAYS take precedence over projected spans).
      - Set `isPeriodActive = span != null`, `isPeriodStart = span != null && cursor == span.startDate`, `isPeriodEnd = span != null && cursor == span.endDate`, `isPeriodConfirmed = span?.isConfirmed ?: true`, `periodFlow = if (span != null && span.isConfirmed) logsByDate[cursor]?.flowIntensity else null`.
      - Keep status dots priority (`SYMPTOM > MOOD > WELLNESS > NOTE`, max 3) unchanged.
  - [x] Register in `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt`:
    - `single<CyclePreferencesStore> { SharedPrefsCyclePreferencesStore(get()) }`
    - `factory { PredictCyclesUseCase(get(), get()) }`
    - Update `factory { GetCalendarMonthUseCase(get(), get(), get()) }`

- [x] Task 3: Projected Period Pill Drawable & TalkBack Accessibility (AC: #5, #6)
  - [x] Update `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/PeriodPillDrawableHelper.kt`:
    - Change return type of `getPillDrawable(...)` from `GradientDrawable` to `Drawable`.
    - When `pill.isConfirmed == true`: keep existing solid `@color/period_confirmed` `GradientDrawable` with LTR/RTL outer corner radii (`10dp` outer, `0dp` inner).
    - When `pill.isConfirmed == false`:
      - Build `GradientDrawable` with `shape = GradientDrawable.RECTANGLE`, fill `@color/period_predicted`, `cornerRadii = radii`, and `setStroke(strokeWidthPx, strokeColor, dashWidthPx, dashGapPx)` where `strokeWidthPx = (1f * density).roundToInt().coerceAtLeast(1)`, `strokeColor = ContextCompat.getColor(context, R.color.period_predicted_border)`, `dashWidthPx = 4f * density`, `dashGapPx = 3f * density`.
      - Wrap in a `LayerDrawable` with negative horizontal insets (`-strokeWidthPx`) on connected inner edge(s) so adjacent cells of a multi-day projected span connect seamlessly without vertical dashed seams between cells (mirroring left/right insets for RTL):
        - Extract pure-Kotlin `internal fun computeStrokeEdgeInsets(isStart: Boolean, isEnd: Boolean, isRtl: Boolean, strokeWidthPx: Int): Pair<Int, Int>` returning `(leftInsetPx, rightInsetPx)` for unit testing.
  - [x] Update `app/src/main/res/values/strings.xml`:
    - Add `<string name="cd_period_projected">Projected period day</string>` next to `cd_period_active` / `cd_period_active_flow`.
  - [x] Update `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarAccessibilityFormatter.kt`:
    - Add `val periodProjected: String` to `Labels` (sourced from `R.string.cd_period_projected`).
    - When `day.periodPill != null && !day.periodPill.isConfirmed`, append `labels.periodProjected` (skipping `periodActive` / `periodFlow`) so TalkBack announces `"Tuesday, December 1, 2026. Projected period day."` (and still appends any logged note categories for that date if present).
  - [x] Verify `CalendarDayAdapter.kt` needs zero extra view allocations (it already binds `binding.viewPeriodPill.background = PeriodPillDrawableHelper.getPillDrawable(...)` and `CalendarAccessibilityFormatter.formatDayDescription(...)`).

- [x] Task 4: Comprehensive Unit Tests & Automated Verification (AC: #1..#8)
  - [x] Create `app/src/test/java/com/example/myfoodtracker/domain/usecase/PredictCyclesUseCaseTest.kt`:
    - 0 confirmed spans -> empty `projectedSpans`, `usedAdaptiveAverage = false`, `validCyclesUsed = 0`.
    - 1 confirmed span (0 completed cycles) -> cold-start baseline `28d` / `5d` projected from `span.startDate + 28`.
    - 2 confirmed spans (1 completed cycle) and 3 confirmed spans (2 completed cycles) -> still uses cold-start baseline (`< 3` completed cycles).
    - Custom baseline in `CyclePreferencesStore` (e.g., `30d` cycle, `4d` duration) -> cold-start uses custom baseline.
    - 4 confirmed spans (3 completed cycles, e.g. `27, 28, 30` with bleeding `4, 5, 6`) -> switches to adaptive rolling average (`round(28.33) = 28`, `round(5.0) = 5`, `usedAdaptiveAverage = true`, `validCyclesUsed = 3`).
    - Rounding half-up check (e.g. `28, 28, 29, 29` -> mean `28.5` -> `29`; bleeding `4, 4, 5, 5` -> `4.5` -> `5`).
    - 6 completed cycles -> uses all 6; 8 completed cycles -> uses ONLY the most recent 6 (ignoring oldest 2).
    - Anomaly filtering boundaries: `17d` excluded (anomaly), `18d` included (valid), `60d` included (valid), `61d` excluded (anomaly).
    - 3 total completed cycles where 1 is an anomaly (e.g., `28, 65, 29`) -> only 2 valid cycles remain -> falls back to cold-start baseline!
    - Explicit anomaly inclusion override in `CyclePreferencesStore` for that `65d` cycle -> now 3 valid cycles -> switches to adaptive average including `65d`!
    - 1-day bridged gap within a span -> does not split a single period into two bogus short cycles.
    - Unconfirmed `PeriodLog` rows (`isConfirmed = false`) -> ignored in cycle math.
    - Multi-month `horizonEndDate` -> projects repeating future spans covering the entire horizon.
  - [x] Update `app/src/test/java/com/example/myfoodtracker/domain/usecase/GetCalendarMonthUseCaseTest.kt`:
    - Update setup to construct `PredictCyclesUseCase(periodRepository, FakeCyclePreferencesStore())` and pass it into `GetCalendarMonthUseCase`.
    - Add tests verifying projected pill `isPeriodActive = true`, `isPeriodConfirmed = false`, `isPeriodStart`/`isPeriodEnd`, `periodFlow = null`, and confirmed-over-projected precedence when a confirmed log overlaps a projected date.
  - [x] Update `app/src/test/java/com/example/myfoodtracker/presentation/ui/calendar/PeriodPillDrawableHelperTest.kt`:
    - Add tests for `computeStrokeEdgeInsets` covering single-day, start-only, middle, and end-only pills in both LTR and RTL.
  - [x] Update `app/src/test/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarAccessibilityFormatterTest.kt`:
    - Add `periodProjected = "Projected period day"` to existing label fixtures and add tests for projected-only day and projected day + logged journal note.
  - [x] Update `app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/CalendarViewModelTest.kt`:
    - Update `GetCalendarMonthUseCase` construction with `PredictCyclesUseCase` + fake `CyclePreferencesStore`.
    - Update cache assertion to track `allLogsQueryCount` (`== 1` before and after `getMonthDays(anchor)`).
    - Add test verifying that logging a confirmed period in Month 1 and calling `refreshMonthData()` produces projected pill bars (`isConfirmed = false`) in Month 2.
  - [x] Run `.\gradlew.bat testDebugUnitTest compileDebugSources :app:assembleDebug :app:assembleDebugAndroidTest` and verify all tests pass with zero errors.
  - [x] Document explicit manual on-device testing checklist in Completion Notes (no Android emulator execution per workspace policy).

### Review Findings

- [x] [Review][Patch] Confirmed-over-projected span overlap leaves projected tail with `isPeriodStart = false` (open unbordered edge) [app/src/main/java/com/example/myfoodtracker/domain/usecase/GetCalendarMonthUseCase.kt:40-56]
- [x] [Review][Patch] `CompletedCycle.endDate` stores bleeding span end date instead of completed cycle end date (`nextSpan.startDate.minusDays(1)`) [app/src/main/java/com/example/myfoodtracker/domain/usecase/PredictCyclesUseCase.kt:140-148]
- [x] [Review][Patch] `LayerDrawable` negative horizontal insets leak negative padding onto `view_period_pill` across `RecyclerView` recycling [app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/PeriodPillDrawableHelper.kt:61-63]
- [x] [Review][Patch] Remove 4 unused imports in `PredictCyclesUseCase.kt` (`CalendarDaySummary`, `DailyEntry`, `StatusDotCategory`, `DailyEntryRepository`) [app/src/main/java/com/example/myfoodtracker/domain/usecase/PredictCyclesUseCase.kt:3-12]
- [x] [Review][Patch] Change `PredictCyclesUseCase.computeFromLogs` visibility from `public` to `internal` per Task 2 / AD-4 [app/src/main/java/com/example/myfoodtracker/domain/usecase/PredictCyclesUseCase.kt:34]
- [x] [Review][Patch] Guard `SharedPrefsCyclePreferencesStore` `getInt`/`getStringSet` reads with `runCatching` against corrupt/wrong-type `ClassCastException` [app/src/main/java/com/example/myfoodtracker/data/local/SharedPrefsCyclePreferencesStore.kt:16-68]
- [x] [Review][Patch] Enforce `startDate <= endDate` invariant in `PeriodSpan` init block to prevent negative `durationDays` [app/src/main/java/com/example/myfoodtracker/domain/model/PeriodSpan.kt:6-17]
- [x] [Review][Patch] Add explicit `N = 5` rolling-average unit test case required by AC #8 [app/src/test/java/com/example/myfoodtracker/domain/usecase/PredictCyclesUseCaseTest.kt]
- [x] [Review][Patch] Strengthen unit test assertions for overlapped projected tail `isPeriodStart`/`isPeriodEnd`, read-side clamping, and no-op prune write guard [app/src/test/java/com/example/myfoodtracker/domain/usecase/GetCalendarMonthUseCaseTest.kt:236-263]

## Dev Notes

### Why This Story Exists (Root Cause & Goals)
- Epic 3 delivered the 7-column monthly calendar grid, solid crimson confirmed period pill bars, category status dots, and the Unified Daily Entry Sheet. Currently, `PeriodPillUiModel.isConfirmed` is always `true`, `PeriodPillDrawableHelper` always draws solid `@color/period_confirmed`, and no future cycle projection engine exists.
- Story 4.1 implements the pure-Kotlin adaptive Cycle Prediction Engine (`FR-2` predicted spans, `FR-8` cold-start defaults, `FR-9` 3вЂ“6 cycle rolling average, `FR-10` `< 18d` / `> 60d` anomaly filtering) and renders projected future cycles on `CalendarFragment` as visually unmistakable 30% pastel + `1dp` dashed-border pill bars with `"Projected period day."` TalkBack announcements.
- It also establishes `CyclePreferencesStore` and `CompletedCycle` metadata cleanly so Story 4.2 (Settings baseline inputs & anomaly inclusion toggles) plugs directly into the exact same domain UseCase and store with zero math duplication (`AD-11`).

### Architecture Compliance & Guardrails
- **AD-1 (Clean Architecture Layer Boundaries):**
  - `CyclePrediction`, `CompletedCycle`, `CycleDefaults`, `CyclePreferencesStore` (interface), and `PredictCyclesUseCase` live in `domain/` with **zero** `android.*` or `androidx.room3.*` imports.
  - `SharedPrefsCyclePreferencesStore` lives in `data/local/` and implements `domain/repository/CyclePreferencesStore`.
- **AD-2 (Synchronous Local DB Access):**
  - Keep all `PeriodRepository` / `PredictCyclesUseCase` / `GetCalendarMonthUseCase` calls synchronous (no `suspend` / coroutines for local Room DB queries).
- **AD-4 (UseCase Factory Pattern):**
  - `PredictCyclesUseCase` exposes `operator fun invoke(horizonEndDate: LocalDate? = null): CyclePrediction` and is registered as `factory` in `AppModule.kt`.
- **AD-6 (Centralized Koin DI):**
  - Register `single<CyclePreferencesStore> { SharedPrefsCyclePreferencesStore(get()) }`, `factory { PredictCyclesUseCase(get(), get()) }`, and update `factory { GetCalendarMonthUseCase(get(), get(), get()) }` in `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt`.
- **AD-9 (No Database Schema Bump):**
  - Do **NOT** modify `AppDatabase` version (`version = 5`), Room entities, or DAOs. Cycle baseline & anomaly-inclusion overrides live in `SharedPreferences` (`CyclePreferencesStore`) for v1 per `AD-11`.
- **AD-10 (Nutrition Isolation):**
  - Zero touches to Nutrition files (`DashboardFragment`, `MealRepository`, etc.) and zero Nutrition colors in Calendar UI.
- **AD-11 (Single Cycle Prediction UseCase & Logic Centralization):**
  - Contiguous `PeriodSpan` reconstruction (`gap <= 1` day), anomaly filtering (`< 18` or `> 60` days), and rolling-average projection (28/5 cold-start, 3вЂ“6 cycle rolling average) MUST live in `PredictCyclesUseCase` вЂ” remove the duplicate `reconstructPeriodSpans` from `GetCalendarMonthUseCase` and delegate to `PredictCyclesUseCase`.
  - Tapping a projected period day on the calendar still opens `DailyEntryBottomSheet` with *"Period active today"* OFF (because `GetDailyRecordUseCase` reads actual `period_logs` rows only).

### Exact Cycle Prediction Algorithm Contract (`addendum.md В§2` & `FR-8..10`)
1. **Confirmed Spans**:
   - Filter `periodRepository.getAllLogs()` to `it.isConfirmed`, sort by `date ASC`.
   - Group consecutive logs where `ChronoUnit.DAYS.between(previous.date, current.date) - 1 <= 1` into `PeriodSpan(startDate, endDate, isConfirmed = true)`.
   - `span.durationDays = ChronoUnit.DAYS.between(startDate, endDate).toInt() + 1`.
2. **Completed Cycles**:
   - If `confirmedSpans.size < 2`: `completedCycles = emptyList()`.
   - Otherwise for `i in 0 until (confirmedSpans.size - 1)`:
     - `cycleLengthDays = ChronoUnit.DAYS.between(confirmedSpans[i].startDate, confirmedSpans[i + 1].startDate).toInt()`
     - `bleedingDurationDays = confirmedSpans[i].durationDays` (the bleeding length of the completed cycle `i`; the last span `confirmedSpans.last()` may still be ongoing and is excluded from the completed-cycle average).
     - `isAnomaly = cycleLengthDays < 18 || cycleLengthDays > 60` (`18` and `60` are VALID; `17` and `61` are ANOMALIES).
     - `isIncludedInPrediction = !isAnomaly || includedAnomalyDates.contains(confirmedSpans[i].startDate)`.
3. **Rolling Average vs Cold-Start**:
   - `validWindow = completedCycles.filter { it.isIncludedInPrediction }.takeLast(6)`.
   - If `validWindow.size >= 3`:
     - `predictedCycleLengthDays = validWindow.map { it.cycleLengthDays }.average().roundToInt().coerceAtLeast(1)`
     - `predictedBleedingDurationDays = validWindow.map { it.bleedingDurationDays }.average().roundToInt().coerceAtLeast(1)`
     - `usedAdaptiveAverage = true`
   - Else (`< 3` valid cycles, including when anomaly exclusion drops valid count below 3):
     - `predictedCycleLengthDays = cyclePreferencesStore.getBaselineCycleLength()` (default `28`)
     - `predictedBleedingDurationDays = cyclePreferencesStore.getBaselinePeriodDuration()` (default `5`)
     - `usedAdaptiveAverage = false`
4. **Projected Spans**:
   - If `confirmedSpans.isEmpty()`: return `emptyList()`.
   - Anchor: `lastStart = confirmedSpans.last().startDate`.
   - For `k = 1, 2, ...` up to `MAX_PROJECTED_CYCLES` (`120`):
     - `projectedStart = lastStart.plusDays(k.toLong() * predictedCycleLengthDays)`
     - `projectedEnd = projectedStart.plusDays((predictedBleedingDurationDays - 1).toLong())`
     - Always include `k = 1`; for `k >= 2`, stop once `horizonEndDate == null || projectedStart.isAfter(horizonEndDate)`.
     - Emit `PeriodSpan(startDate = projectedStart, endDate = projectedEnd, isConfirmed = false)`.
5. **Precedence in `GetCalendarMonthUseCase`**:
   - Confirmed spans are checked before projected spans for every cell in `gridStartDate..gridEndDate`. A confirmed day NEVER turns into a projected day.

### Existing Files to Touch (Current State -> Changes -> Preserved Behaviors)

1. `app/src/main/java/com/example/myfoodtracker/domain/model/PeriodSpan.kt` (**UPDATE**):
   - **Current state:** `data class PeriodSpan(val startDate: LocalDate, val endDate: LocalDate, val isConfirmed: Boolean = true)` with `contains(date)`.
   - **What changes:** Add computed `val durationDays: Int` (inclusive day count).
   - **Preserve:** Constructor signature and `contains(date)`.
2. `app/src/main/java/com/example/myfoodtracker/domain/usecase/GetCalendarMonthUseCase.kt` (**UPDATE**):
   - **Current state:** Queries `periodRepository.getLogsByDateRange(gridStart - 14, gridEnd + 14)`, reconstructs confirmed spans locally via `reconstructPeriodSpans`, queries `dailyEntryRepository.getEntriesByDateRange`, builds `CalendarDaySummary` map.
   - **What changes:** Inject `PredictCyclesUseCase`; fetch `periodRepository.getAllLogs().filter { it.isConfirmed }` once, call `predictCyclesUseCase.computeFromLogs(confirmedLogs, horizonEndDate = gridEndDate)` to get both confirmed and projected spans; check confirmed spans before projected spans; set `periodFlow = null` on projected days; remove duplicated `reconstructPeriodSpans`.
   - **Preserve:** `computeStatusDots` deterministic priority (`SYMPTOM > MOOD > WELLNESS > NOTE`, max 3), bridged 1-day gap behavior, blank-symptom filtering, and `CalendarDaySummary` shape.
3. `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/PeriodPillDrawableHelper.kt` (**UPDATE**):
   - **Current state:** Returns `GradientDrawable` hardcoded to `@color/period_confirmed` with LTR/RTL outer corner radii (`10dp` outer, `0dp` inner).
   - **What changes:** Return `Drawable`; branch on `pill.isConfirmed`. When `false`, fill with `@color/period_predicted`, apply `1dp` dashed `@color/period_predicted_border` stroke (`4dp` dash, `3dp` gap), and wrap in `LayerDrawable` with `-strokeWidthPx` inset on connected inner horizontal edge(s) (LTR/RTL aware) so multi-day projected pills render without vertical dashed seams between adjacent cells. Expose pure-Kotlin `computeStrokeEdgeInsets(...)` for unit tests.
   - **Preserve:** Confirmed pill appearance and `computeCornerRadii(...)` LTR/RTL behavior.
4. `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarAccessibilityFormatter.kt` (**UPDATE**):
   - **Current state:** When `day.periodPill != null`, always announces `periodActive` or `periodActiveFlowTemplate`.
   - **What changes:** Add `periodProjected` to `Labels` (from `R.string.cd_period_projected`); when `day.periodPill != null && !day.periodPill.isConfirmed`, announce `labels.periodProjected` instead of `periodActive`.
   - **Preserve:** Confirmed period flow announcements, today template, localized category note list formatting, and plain-day fallback.
5. `app/src/main/res/values/strings.xml` (**UPDATE**):
   - **Current state:** Has `cd_period_active`, `cd_period_active_flow`, etc.
   - **What changes:** Add `<string name="cd_period_projected">Projected period day</string>`.
   - **Preserve:** All existing calendar and daily-entry strings.
6. `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt` (**UPDATE**):
   - **Current state:** Registers `PeriodRepository`, `DailyEntryRepository`, `GetCalendarMonthUseCase(get(), get())`, and shared `SharedPreferences` singleton (`SharedPrefsSessionStorage.PREFS_NAME`).
   - **What changes:** Register `single<CyclePreferencesStore> { SharedPrefsCyclePreferencesStore(get()) }`, `factory { PredictCyclesUseCase(get(), get()) }`, and update `factory { GetCalendarMonthUseCase(get(), get(), get()) }`.
   - **Preserve:** All existing DB, Nutrition, Auth, Backup, and ViewModel registrations.

### New Files to Create

1. `app/src/main/java/com/example/myfoodtracker/domain/model/CyclePrediction.kt`
2. `app/src/main/java/com/example/myfoodtracker/domain/repository/CyclePreferencesStore.kt`
3. `app/src/main/java/com/example/myfoodtracker/data/local/SharedPrefsCyclePreferencesStore.kt`
4. `app/src/main/java/com/example/myfoodtracker/domain/usecase/PredictCyclesUseCase.kt`
5. `app/src/test/java/com/example/myfoodtracker/domain/usecase/PredictCyclesUseCaseTest.kt`
6. `app/src/test/java/com/example/myfoodtracker/data/local/SharedPrefsCyclePreferencesStoreTest.kt`

### Visual & Token Alignment (Already Defined in `colors.xml` & `values-night/colors.xml`!)
- `@color/period_predicted`: `#F2D5DC` (light) / `#4A2530` (dark) вЂ” already exists!
- `@color/period_predicted_border`: `#C96B82` (light) / `#D97B93` (dark) вЂ” already exists!
- `@color/period_confirmed`: `#B8324F` (light) / `#D9536F` (dark) вЂ” already exists!
- `item_calendar_day.xml` already has `period_pill_container` (`20dp` height, `0dp` horizontal padding) and `view_period_pill` (`match_parent` x `match_parent`) вЂ” **no XML layout changes needed**, preserving 60fps zero-allocation recycling.

### Previous Story & Git Intelligence (Stories 3.2 & 3.3 вЂ” commits `b212efd`, `4a4d57e`)
- `SharedPrefsPasscodeLockStore` (`data/local/SharedPrefsPasscodeLockStore.kt`) establishes the exact pattern for `SharedPreferences`-backed domain stores: domain interface in `domain/repository/`, `SharedPreferences`-injecting impl in `data/local/`, registered in `AppModule.kt` using the existing `SharedPreferences` singleton, using `.commit()` for crash-safe persistence.
- `CalendarDayAdapter.kt` already resolves `isRtl` safely from `context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL` (fixing Story 3.2's pre-attach RTL bug).
- `CalendarFragment.kt` already refreshes `[targetPosition - 1, targetPosition + 1]` on `REQUEST_KEY_SAVED` and calls `calendarViewModel.refreshMonthData()` in `onResume()`, so editing period logs in `DailyEntryBottomSheet` automatically recalculates projections on the current and adjacent months.
- Remember to update existing test fakes in `GetCalendarMonthUseCaseTest.kt` and `CalendarViewModelTest.kt` whenever `GetCalendarMonthUseCase`'s constructor changes.

### Anti-Patterns to Avoid
- **DO NOT** duplicate `reconstructPeriodSpans` in both `PredictCyclesUseCase` and `GetCalendarMonthUseCase` (violates `AD-11`).
- **DO NOT** write projected spans into `period_logs` in Room DB вЂ” projections are strictly computed in-memory domain models (`PeriodSpan(isConfirmed = false)`).
- **DO NOT** mutate the `Set<String>` returned by `SharedPreferences.getStringSet(...)` directly вЂ” always copy to a new `MutableSet<String>` before modifying and writing back.
- **DO NOT** render fertile windows, ovulation indicators, or medical advice (explicitly forbidden by PRD В§5 & `UX-DR12`).
- **DO NOT** average `< 3` valid cycles when anomaly exclusion drops the valid count below 3 вЂ” always fall back to `CyclePreferencesStore` baseline.
- **DO NOT** include `confirmedSpans.last().durationDays` in the rolling average of completed cycles (the latest period may still be in progress).
- **DO NOT** launch or run the Android emulator (workspace no-emulator policy; verify with `testDebugUnitTest`, `compileDebugSources`, `:app:assembleDebug`, `:app:assembleDebugAndroidTest`, and include a manual on-device test notice).

### Project Structure Notes
- Aligns cleanly with `ARCHITECTURE-SPINE.md` Structural Seed:
  - `domain/model/CyclePrediction.kt`, `domain/model/PeriodSpan.kt`
  - `domain/repository/CyclePreferencesStore.kt`
  - `domain/usecase/PredictCyclesUseCase.kt`, `domain/usecase/GetCalendarMonthUseCase.kt`
  - `data/local/SharedPrefsCyclePreferencesStore.kt`
  - `presentation/ui/calendar/PeriodPillDrawableHelper.kt`, `CalendarAccessibilityFormatter.kt`
  - `di/AppModule.kt`

### References
- [Source: _bmad-output/initiative-mynotes/archive-v6/epics.md#Story 4.1]
- [Source: _bmad-output/initiative-mynotes/prd-MyFoodTracker-2026-10-31/prd-MyFoodTracker-2026-10-31.md#FR-2, FR-8, FR-9, FR-10, В§5 Explicit Non-Goals]
- [Source: _bmad-output/initiative-mynotes/prd-MyFoodTracker-2026-10-31/addendum.md#2. Cycle Prediction Math & Anomaly Algorithm]
- [Source: _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md#AD-1, AD-2, AD-4, AD-6, AD-9, AD-10, AD-11]
- [Source: _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md#Period & Rhythm Tokens, Component 3 Continuous Period Pill Bar]
- [Source: _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md#Component 3, State Patterns, Accessibility Floor, Flow 3]
- [Source: _bmad-output/project-context.md#Critical Implementation Rules & Development Workflow Rules]

## Dev Agent Record

### Agent Model Used

Mistral Medium 3.5 (Mistral Vibe coding agent)

### Debug Log References

- `./gradlew.bat testDebugUnitTest` вЂ” BUILD SUCCESSFUL, 580 tests completed, 0 failures.
- `./gradlew.bat compileDebugSources :app:assembleDebug :app:assembleDebugAndroidTest` вЂ” BUILD SUCCESSFUL.
- One test-only compile iteration was needed: fake `CyclePreferencesStore` properties initially clashed with interface getters on the JVM (platform declaration clash) вЂ” renamed fake backing fields to `storedBaselineCycleLength` / `storedBaselinePeriodDuration` / `storedIncludedAnomalyStartDates`.
- One logic fix during red-green: `PeriodPillDrawableHelper.computeStrokeEdgeInsets` initially inverted the RTL connected-edge condition (`isEnd` instead of `!isEnd`); corrected so RTL start-only pills hide the left edge and RTL end-only pills hide the right edge, verified by the new inset unit tests.

### Completion Notes List

- Implemented the pure-Kotlin cycle prediction engine exactly per the addendum contract: contiguous confirmed span reconstruction (gap <= 1 day) now lives ONLY in `PredictCyclesUseCase.reconstructPeriodSpans` (AD-11); the duplicate in `GetCalendarMonthUseCase` was removed and the use case now delegates.
- `GetCalendarMonthUseCase` fetches confirmed logs once via `periodRepository.getAllLogs().filter { it.isConfirmed }`, passes them to `predictCyclesUseCase.computeFromLogs(logs, horizonEndDate = gridEndDate)` (single repository read), and checks confirmed spans before projected spans per cell (confirmed always wins). `periodFlow` is only populated on confirmed days (`null` on projected days).
- Projection behavior: 0 confirmed spans -> no projections; < 3 valid completed cycles -> cold-start baseline from `CyclePreferencesStore` (defaults 28d / 5d, coerced 18..60 / 1..15); >= 3 valid cycles -> half-up rounded rolling mean over the last 6 valid completed cycles. Anomaly bounds: < 18 or > 60 days excluded unless the cycle start date is explicitly included in the store; boundary values 18 and 60 are valid, 17 and 61 are anomalies. Safety cap of 120 projected cycles; k = 1 always emitted.
- Projected pill rendering: `PeriodPillDrawableHelper.getPillDrawable` now returns `Drawable`; unconfirmed pills render `@color/period_predicted` fill with a 1dp dashed `@color/period_predicted_border` stroke (4dp dash / 3dp gap) wrapped in a `LayerDrawable` whose negative horizontal insets hide the dashed stroke on edges connected to a neighbouring projected day (no vertical seams; LTR/RTL aware via pure-Kotlin `computeStrokeEdgeInsets`). Confirmed pill appearance is unchanged. No layout or adapter changes were required (zero extra view allocations).
- TalkBack: new `cd_period_projected` string ("Projected period day"); `CalendarAccessibilityFormatter` announces the projected label instead of "Period active" for unconfirmed pills while still appending logged note categories; confirmed flow announcements unchanged.
- DI: registered `single<CyclePreferencesStore> { SharedPrefsCyclePreferencesStore(get()) }` (shared SharedPreferences singleton, commit() persistence, defensive getStringSet copies, ISO-8601 date parsing with runCatching, pruneStaleAnomalyOverrides ready for Story 5.2 restore) and `factory { PredictCyclesUseCase(get(), get()) }`; `GetCalendarMonthUseCase` now registered with 3 dependencies. No Room schema changes (AD-9); no Nutrition touches (AD-10); no suspend/coroutines introduced (AD-2).
- Manual on-device testing checklist (NOT executed вЂ” workspace no-emulator policy; requires manual verification on a device):
  1. Log a confirmed period span (e.g. 5 days) via Daily Entry Sheet, then navigate forward 1вЂ“2 months: verify pastel pill bars with dashed borders appear on predicted dates and have no vertical seams across adjacent days.
  2. Verify a projected day tapped opens Daily Entry Bottom Sheet with "Period active today" OFF.
  3. Log a second/third/fourth period across ~28-day gaps and verify projections re-anchor from the newest confirmed start and stay visually distinct from confirmed solid crimson bars.
  4. Enable TalkBack and focus a projected day: expect "вЂ¦, Projected period day." and, when a journal note exists, the combined announcement.
  5. Rotate device / switch dark theme: projected bars use dark palette (#4A2530 / #D97B93).
  6. Switch system language to RTL (e.g. Arabic) and verify pill bars mirror and remain seamless.

### File List

- app/src/main/java/com/example/myfoodtracker/domain/model/PeriodSpan.kt (modified)
- app/src/main/java/com/example/myfoodtracker/domain/model/CyclePrediction.kt (new)
- app/src/main/java/com/example/myfoodtracker/domain/repository/CyclePreferencesStore.kt (new)
- app/src/main/java/com/example/myfoodtracker/domain/usecase/PredictCyclesUseCase.kt (new)
- app/src/main/java/com/example/myfoodtracker/domain/usecase/GetCalendarMonthUseCase.kt (modified)
- app/src/main/java/com/example/myfoodtracker/data/local/SharedPrefsCyclePreferencesStore.kt (new)
- app/src/main/java/com/example/myfoodtracker/di/AppModule.kt (modified)
- app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/PeriodPillDrawableHelper.kt (modified)
- app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarAccessibilityFormatter.kt (modified)
- app/src/main/res/values/strings.xml (modified)
- app/src/test/java/com/example/myfoodtracker/domain/usecase/PredictCyclesUseCaseTest.kt (new)
- app/src/test/java/com/example/myfoodtracker/domain/usecase/GetCalendarMonthUseCaseTest.kt (modified)
- app/src/test/java/com/example/myfoodtracker/data/local/SharedPrefsCyclePreferencesStoreTest.kt (new)
- app/src/test/java/com/example/myfoodtracker/presentation/ui/calendar/PeriodPillDrawableHelperTest.kt (modified)
- app/src/test/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarAccessibilityFormatterTest.kt (modified)
- app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/CalendarViewModelTest.kt (modified)

## Change Log

- 2026-12-06: Story 4.1 implemented вЂ” cycle prediction engine (`PredictCyclesUseCase`, `CyclePrediction`, `CycleDefaults`, `CompletedCycle`), `CyclePreferencesStore` contract + `SharedPrefsCyclePreferencesStore`, calendar integration with confirmed-over-projected precedence, projected dashed pill rendering with seam-free LayerDrawable insets, "Projected period day" TalkBack support, Koin registrations, and 40+ new/updated JVM unit tests. All 580 unit tests pass; assembleDebug and assembleDebugAndroidTest succeed.
