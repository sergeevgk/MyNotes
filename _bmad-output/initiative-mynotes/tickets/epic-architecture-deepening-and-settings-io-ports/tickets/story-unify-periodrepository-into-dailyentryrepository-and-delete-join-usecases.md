---
id: 2
type: story
title: "Unify PeriodRepository Into DailyEntryRepository and Delete Join UseCases"
parent: epic-architecture-deepening-and-settings-io-ports
covers: [E08-REQ-05, E08-REQ-06]
okrs: []
invariants: [INV-1, INV-2, INV-3, INV-5]
context:
  - _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
  - AGENTS.md
  - app/src/main/java/com/example/mynotes/data/repository/DailyEntryRepositoryImpl.kt
  - app/src/main/java/com/example/mynotes/data/repository/PeriodRepositoryImpl.kt
after: [1]
refined: true
hitl: false
risk: low
---

# Unify PeriodRepository Into DailyEntryRepository and Delete Join UseCases

## Description

Merge the read-only `PeriodRepository` / `PeriodRepositoryImpl` into `DailyEntryRepository` / `DailyEntryRepositoryImpl` so reads and atomic writes for both `daily_entries` and `period_logs` live behind one repository seam. Delete the shallow join UseCases `GetDailyRecordUseCase` and `HasCalendarHistoryUseCase`, update Koin bindings in `AppModule.kt`, and consolidate duplicate test fakes across unit test suites.

## Requirements

- **E08-REQ-05 — Unified `DailyEntryRepository` Seam:** `DailyEntryRepository` and `DailyEntryRepositoryImpl` shall own all reads and atomic writes for both `daily_entries` and `period_logs`, removing `PeriodRepository` and `PeriodRepositoryImpl`.
- **E08-REQ-06 — Remove Shallow Calendar Join UseCases:** `GetDailyRecordUseCase` and `HasCalendarHistoryUseCase` shall be removed, with callers invoking `DailyEntryRepository` directly and test suites consolidated to one repository fake.

## Invariants & Boundaries

- Binding invariants: `INV-1` (Room v5 Schema Compatibility), `INV-2` (Pure Kotlin Domain & Port Seams), `INV-3` (Dual-Domain Isolation), `INV-5` (No Automated Emulator Runs).
- Must not change: `DailyEntryDao` / `PeriodLogDao` schemas, Room v5 tables, or any Calendar / Daily Entry / Cycle Prediction / Historical Import behavior.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E08-REQ-05 | Build project and inspect `domain/repository/` & `data/repository/` | `PeriodRepository` and `PeriodRepositoryImpl` no longer exist; `DailyEntryRepository` exposes all period-log and daily-entry reads/writes | Compile check + `testDebugUnitTest` |
| E08-REQ-06 | Run Calendar, DailyEntry, CyclePrediction, and HistoricalImport unit test suites | `GetDailyRecordUseCase` and `HasCalendarHistoryUseCase` removed; all suites pass with a single `FakeDailyEntryRepository` | `./gradlew testDebugUnitTest` |

Verify: `./gradlew testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` passes with zero regressions across Calendar, Daily Entry, Cycle Prediction, and Historical Import.

## References

- parent — _bmad-output/initiative-mynotes/tickets/epic-architecture-deepening-and-settings-io-ports/epic-architecture-deepening-and-settings-io-ports.md, section Requirements
- architecture — _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md, section Invariants & Rules
- agents — AGENTS.md, section Conventions that differ from defaults
