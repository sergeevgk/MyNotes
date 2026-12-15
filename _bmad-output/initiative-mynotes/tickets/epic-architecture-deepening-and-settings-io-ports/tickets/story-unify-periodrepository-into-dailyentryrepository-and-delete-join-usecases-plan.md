---
title: 'Unify PeriodRepository Into DailyEntryRepository and Delete Join UseCases'
type: refactor
ticket: '2'
created: '2026-12-15'
status: built
baseline_revision: '5c22d1cb9f2424d41f2b5a056cfcf4ae2127d748'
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
  - app/src/main/java/com/example/mynotes/data/repository/DailyEntryRepositoryImpl.kt
  - app/src/main/java/com/example/mynotes/data/repository/PeriodRepositoryImpl.kt
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E08-REQ-05, E08-REQ-06, INV-1, INV-2, INV-3, INV-5

**Problem:** `PeriodRepository` is a read-only 4-method interface whose atomic writes (`saveDailyRecord`, `applyHistoricalImport`) already live in `DailyEntryRepository`, forcing two shallow join UseCases (`GetDailyRecordUseCase`, `HasCalendarHistoryUseCase`), dual constructor parameters across Calendar/Import UseCases, and duplicate `FakePeriodRepository`/`FakeDailyEntryRepository` test fakes across 9 JVM test suites.

**Approach:** Merge all `PeriodRepository` reads and `PeriodLogEntity` mapping into `DailyEntryRepository` / `DailyEntryRepositoryImpl` (adding `getDailyRecord` and `hasAnyHistory` helpers on the unified seam), delete `PeriodRepository`, `PeriodRepositoryImpl`, `GetDailyRecordUseCase`, and `HasCalendarHistoryUseCase`, rewire callers and `AppModule.kt`, and consolidate the test fakes into one shared `FakeDailyEntryRepository`.

## Boundaries & Constraints

**Always:** INV-1 (`AppDatabase` stays at `version = 5`, `exportSchema = true`, `BackupDatabaseUseCase` lockstep constants and `DailyEntryDao`/`PeriodLogDao` schemas untouched); INV-2 (zero `android.*`/`androidx.*` imports in `domain/`); INV-3 (keep `DailyEntry`/`PeriodLog` strictly decoupled from Nutrition repositories/entities); INV-5 (verify with `testDebugUnitTest`, `:app:assembleDebug`, `:app:assembleDebugAndroidTest`; no emulator runs). Register all Koin bindings centrally in `AppModule.kt`.

**Never:** Do not alter `DailyEntryDao` or `PeriodLogDao` SQL/schemas or Room v5 tables; do not change Calendar, Daily Entry, Cycle Prediction, or Historical Import runtime behavior; do not touch Nutrition repositories or UseCases covered by story `8.3` (`FoodSearchViewModel.recentFoods()` and the 8 Nutrition/Session pass-through UseCases).

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| E08-REQ-05 | Period log reads via `DailyEntryRepository` | Valid/malformed `PeriodLogEntity` rows in `PeriodLogDao` (`getByDateRange`, `getAll`, `getByDate`, `hasAnyLogs`) | Unparseable dates skipped via `mapNotNull`; unknown `flowIntensity` defaults to `FlowIntensity.MEDIUM` | Malformed rows silently dropped; no crash |
| E08-REQ-06 | Unified `getDailyRecord(date)` | Date with entry only, period log only, both, or neither | Returns `DailyRecord(date, dailyEntry, periodLog)` matching previous `GetDailyRecordUseCase` output | Missing rows return `null` fields |
| E08-REQ-06 | Unified `hasAnyHistory()` | Empty DB, entries only, period logs only, or both | Returns `true` iff `hasAnyLogs() || hasAnyEntries()` | No error expected |

</frozen-after-approval>

## Code Map

- `app/src/main/java/com/example/mynotes/domain/repository/DailyEntryRepository.kt` (lines 7–22) -- add `getLogsByDateRange`, `getAllLogs`, `getLogByDate`, `hasAnyLogs`, plus default helpers `getDailyRecord(date)` and `hasAnyHistory()`.
- `app/src/main/java/com/example/mynotes/data/repository/DailyEntryRepositoryImpl.kt` (lines 11–73) -- inject `periodLogDao: PeriodLogDao`, implement the 4 period-log reads, and move `PeriodLogEntity.toDomainOrNull()` from `PeriodRepositoryImpl.kt`.
- `app/src/main/java/com/example/mynotes/domain/repository/PeriodRepository.kt` -- delete.
- `app/src/main/java/com/example/mynotes/data/repository/PeriodRepositoryImpl.kt` -- delete.
- `app/src/main/java/com/example/mynotes/domain/usecase/GetDailyRecordUseCase.kt` -- delete.
- `app/src/main/java/com/example/mynotes/domain/usecase/HasCalendarHistoryUseCase.kt` -- delete.
- `app/src/main/java/com/example/mynotes/domain/usecase/GetCalendarMonthUseCase.kt` (lines 10, 19, 29) -- drop `periodRepository` parameter; call `dailyEntryRepository.getAllLogs()`.
- `app/src/main/java/com/example/mynotes/domain/usecase/PredictCyclesUseCase.kt` (lines 9, 19, 24) -- replace `periodRepository: PeriodRepository` with `dailyEntryRepository: DailyEntryRepository`.
- `app/src/main/java/com/example/mynotes/domain/usecase/PreviewHistoricalImportUseCase.kt` (lines 9, 23, 51) -- drop `periodRepository` parameter; call `dailyEntryRepository.getLogsByDateRange(...)`.
- `app/src/main/java/com/example/mynotes/presentation/viewmodel/DailyEntryViewModel.kt` (lines 7, 15, 42) -- replace `getDailyRecordUseCase` with `dailyEntryRepository: DailyEntryRepository` and call `dailyEntryRepository.getDailyRecord(date)`.
- `app/src/main/java/com/example/mynotes/presentation/viewmodel/CalendarViewModel.kt` (lines 10, 26, 67) -- replace `hasCalendarHistoryUseCase` with `dailyEntryRepository: DailyEntryRepository` and call `dailyEntryRepository.hasAnyHistory()`.
- `app/src/main/java/com/example/mynotes/di/AppModule.kt` (lines 13, 24, 39, 42, 139–140, 159–166, 175–176) -- remove `PeriodRepository`, `GetDailyRecordUseCase`, `HasCalendarHistoryUseCase` bindings; update `DailyEntryRepositoryImpl(get(), get())`, `GetCalendarMonthUseCase(get(), get())`, `PreviewHistoricalImportUseCase(get(), get(), get())`; `CalendarViewModel`, `DailyEntryViewModel`, `PredictCyclesUseCase` keep 2-arg `get()` calls now resolving `DailyEntryRepository`.
- `app/src/test/java/com/example/mynotes/data/repository/DailyEntryRepositoryImplTest.kt` & `PeriodRepositoryImplTest.kt` -- merge `PeriodRepositoryImplTest` cases and `FakePeriodLogDao` into `DailyEntryRepositoryImplTest`; delete `PeriodRepositoryImplTest.kt`.
- `app/src/test/java/com/example/mynotes/domain/repository/FakeDailyEntryRepository.kt` (new) -- shared in-memory fake replacing private fakes across `GetCalendarMonthUseCaseTest`, `HistoricalImportUseCasesTest`, `PredictCyclesUseCaseTest`, `PruneStaleAnomalyOverridesUseCaseTest`, `SaveDailyRecordUseCaseTest`, `CalendarViewModelTest`, `DailyEntryViewModelTest`, `DataPortabilityViewModelTest`, and `SettingsViewModelTest`.
- Do not change: `DailyEntryDao.kt`, `PeriodLogDao.kt`, `DailyRecord.kt`, `AppDatabase.kt`, `BackupDatabaseUseCase.kt`, `app/src/androidTest/` (zero references).

## Tasks & Acceptance

**Execution:**
- [x] `app/src/main/java/com/example/mynotes/domain/repository/DailyEntryRepository.kt` -- add the 4 period-log read methods plus default `getDailyRecord(date)` and `hasAnyHistory()` -- E08-REQ-05, E08-REQ-06.
- [x] `app/src/main/java/com/example/mynotes/data/repository/DailyEntryRepositoryImpl.kt` -- accept `PeriodLogDao`, implement period-log reads and `PeriodLogEntity.toDomainOrNull()`, and delete `PeriodRepository.kt` and `PeriodRepositoryImpl.kt` -- E08-REQ-05.
- [x] `app/src/main/java/com/example/mynotes/domain/usecase/` -- delete `GetDailyRecordUseCase.kt` and `HasCalendarHistoryUseCase.kt`; update `GetCalendarMonthUseCase.kt`, `PredictCyclesUseCase.kt`, and `PreviewHistoricalImportUseCase.kt` to use `DailyEntryRepository` -- E08-REQ-05, E08-REQ-06.
- [x] `app/src/main/java/com/example/mynotes/presentation/viewmodel/` -- update `DailyEntryViewModel.kt` and `CalendarViewModel.kt` to inject `DailyEntryRepository` directly -- E08-REQ-06.
- [x] `app/src/main/java/com/example/mynotes/di/AppModule.kt` -- remove deleted bindings and update `DailyEntryRepositoryImpl`, `GetCalendarMonthUseCase`, and `PreviewHistoricalImportUseCase` factories -- E08-REQ-05, E08-REQ-06.
- [x] `app/src/test/java/com/example/mynotes/data/repository/DailyEntryRepositoryImplTest.kt` -- merge `PeriodRepositoryImplTest.kt` coverage (including malformed date/flow edge cases and `getDailyRecord`/`hasAnyHistory` checks) and delete `PeriodRepositoryImplTest.kt` -- E08-REQ-05, E08-REQ-06.
- [x] `app/src/test/java/com/example/mynotes/domain/repository/FakeDailyEntryRepository.kt` -- create one shared in-memory fake (supporting seeded entries/logs, `saveDailyRecord` & `applyHistoricalImport` recording/mutation, and call-count/override hooks needed by existing tests) and migrate all 9 JVM test suites (`GetCalendarMonthUseCaseTest`, `HistoricalImportUseCasesTest`, `PredictCyclesUseCaseTest`, `PruneStaleAnomalyOverridesUseCaseTest`, `SaveDailyRecordUseCaseTest`, `CalendarViewModelTest`, `DailyEntryViewModelTest`, `DataPortabilityViewModelTest`, `SettingsViewModelTest`) to use it -- E08-REQ-06.

**Acceptance Criteria:**
- E08-REQ-05: WHEN `domain/repository/` and `data/repository/` are inspected, `PeriodRepository` and `PeriodRepositoryImpl` shall not exist and `DailyEntryRepository` / `DailyEntryRepositoryImpl` shall expose all daily-entry and period-log reads and atomic writes.
- E08-REQ-06: WHEN `domain/usecase/` and `app/src/test/` are inspected, `GetDailyRecordUseCase` and `HasCalendarHistoryUseCase` shall not exist, callers shall invoke `DailyEntryRepository` directly, and unit test suites shall share a single `FakeDailyEntryRepository`.
- INV-2: WHEN `domain/` imports are checked, zero `android.*` or `androidx.*` imports shall appear.
- INV-5: WHEN `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` runs, all tests and builds shall pass with zero regressions and no emulator invocation.

## Implementation Notes

- 2026-12-15 (dev): Implemented per plan across 24 files (+440/-675 lines). Merged all 4 `PeriodRepository` read methods and `PeriodLogEntity.toDomainOrNull()` into `DailyEntryRepository` / `DailyEntryRepositoryImpl` with default `getDailyRecord(date)` and `hasAnyHistory()` interface methods; deleted `PeriodRepository`, `PeriodRepositoryImpl`, `GetDailyRecordUseCase`, `HasCalendarHistoryUseCase`, and `PeriodRepositoryImplTest`; updated `GetCalendarMonthUseCase`, `PredictCyclesUseCase`, `PreviewHistoricalImportUseCase`, `DailyEntryViewModel`, `CalendarViewModel`, and `AppModule.kt`; consolidated all 9 private test fakes into `app/src/test/java/com/example/mynotes/domain/repository/FakeDailyEntryRepository.kt`.

## Plan Change Log

## Review Triage Log

### 2026-12-15 — Review pass (quick lens)
- verdicts: 0 findings — high 0, medium 0, low 0, false 0, maybe-false 0
- findings: none. Verified all 24 changed/added/deleted files against E08-REQ-05, E08-REQ-06, INV-1, INV-2, INV-3, `AGENTS.md`, and `architecture-MyFoodTracker-2026-09-06.md`.

## Design Notes

Host `getDailyRecord` and `hasAnyHistory` as default methods on `DailyEntryRepository` so `DailyEntryRepositoryImpl` and `FakeDailyEntryRepository` share identical composition semantics without boilerplate:

```kotlin
fun getDailyRecord(date: LocalDate): DailyRecord = DailyRecord(
    date = date,
    dailyEntry = getEntryByDate(date),
    periodLog = getLogByDate(date)
)

fun hasAnyHistory(): Boolean = hasAnyLogs() || hasAnyEntries()
```

Consolidate all 9 private test fakes into `app/src/test/java/com/example/mynotes/domain/repository/FakeDailyEntryRepository.kt` (matching the production package). Inspect each suite's private fake before replacing it so any recording fields (e.g., `savedCalls` in `SaveDailyRecordUseCaseTest`, `applyCalls` or `throwOnApply` in `HistoricalImportUseCasesTest`, call counters in `CalendarViewModelTest`) are supported cleanly on the shared fake with sensible defaults.

## Verification

**Commands:**
- `.\gradlew.bat :app:testDebugUnitTest` (or `./gradlew :app:testDebugUnitTest` in WSL per `AGENTS.md`) -- expected: all unit test suites pass with 0 failures/errors.
- `.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest` -- expected: BUILD SUCCESSFUL.
- Static check: confirm `PeriodRepository`, `PeriodRepositoryImpl`, `GetDailyRecordUseCase`, `HasCalendarHistoryUseCase` have zero remaining references and `domain/` has zero `android.*`/`androidx.*` imports.

**Manual checks (INV-5, deferred to developer):**
- On a physical device: smoke-check Calendar month grid, Daily Entry bottom sheet load/save, Cycle Prediction in Settings, and Historical Import preview/apply.
