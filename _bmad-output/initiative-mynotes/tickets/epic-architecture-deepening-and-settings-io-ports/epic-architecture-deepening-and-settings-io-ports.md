---
type: epic
title: "Architecture Deepening & Settings IO Ports"
parent: initiative-mynotes
covers: [R11, R12, R14]
okrs: []
invariants: [INV-1, INV-2, INV-3, INV-4, INV-5]
sources:
  - _bmad-output/initiative-mynotes/initiative-mynotes.md
  - _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
companions:
  - _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
  - AGENTS.md
after: ["7.2"]
refined: true
risk: medium
---

# Architecture Deepening & Settings IO Ports

## Description

Deepen the three highest-leverage architectural seams across MyNotes (scoped to its two business areas: Health and Logs) following the 2026-12-15 `AD-1` / `AD-4` amendments: (1) pull Backup, Restore, Historical Import, and Log Export IO out of the 1,169-line `SettingsFragment` behind narrow domain ports into a dedicated `DataPortabilityViewModel`; (2) unify read-only `PeriodRepository` into `DailyEntryRepository` and remove the two shallow join UseCases; and (3) localize `FoodSearchViewModel.recentFoods()` out of the ViewModel and delete 8 shallow 1-line Nutrition/Session pass-through UseCases.

## Outcome

Backup, restore, import, and export state machines are fully unit-tested in JVM tests with a thin Android-lifecycle `SettingsFragment`; all Calendar/Journal and Period Span reads and writes cross one `DailyEntryRepository` seam; and Nutrition ViewModels drop 8 pass-through wrappers and a whole-table meal scan with zero user-facing regression.

## Invariants

- **INV-1 — Room v5 Schema Compatibility:** `AppDatabase` shall remain at `version = 5` with `exportSchema = true` and unchanged `BackupDatabaseUseCase` lockstep constants (`AD-9`).
- **INV-2 — Pure Kotlin Domain & Port Seams:** `domain/` shall contain zero `android.*` or `androidx.*` imports, and `presentation/ui/` Fragments shall never inject `data/` classes directly (`AD-1`).
- **INV-3 — Dual-Domain Isolation:** `DailyEntry` / `PeriodLog` (Notes/Health) and `MealEntry` / `FoodItem` / `Recipe` / `WaterLog` (Nutrition) shall remain strictly decoupled (`AD-10`, `R14`).
- **INV-4 — Portrait-Only, Frozen TalkBack & BiometricPrompt:** UI shall remain portrait-only with no new TalkBack prose and unchanged Settings `BiometricPrompt` App Lock behavior (`AD-13`).
- **INV-5 — No Automated Emulator Runs:** Verification shall use `testDebugUnitTest`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest`, deferring SAF/UI smoke checks to manual device testing.

## Requirements

- **E08-REQ-01 — Domain IO Ports for Data Portability:** `domain/` shall define narrow, pure-Kotlin port interfaces for database backup/restore, historical CSV/JSON import reading, and log export writing, implemented by adapters in `data/`.
- **E08-REQ-02 — Dedicated `DataPortabilityViewModel`:** `DataPortabilityViewModel` shall own the `Dispatchers.IO` coroutines, state transitions, and temp-file cleanup for Backup/Restore, Historical Import, and Log Export, leaving `SettingsViewModel` focused on Profile, App Lock, and Cycle settings.
- **E08-REQ-03 — Thin `SettingsFragment` Shell:** `SettingsFragment` shall retain only View Binding, SAF `ActivityResultLauncher` pickers, dialogs, and `BiometricPrompt`, with zero direct injection of `DatabaseBackupManager`, `HistoricalImportFileReader`, or `LogExportFileWriter`.
- **E08-REQ-04 — JVM Coverage of Portability State Machines:** JVM unit tests (`DataPortabilityViewModelTest`) shall verify backup prepare/save/failure/cleanup, restore validate/stage/abort/invalid, historical import preview/apply/error, and log export flows using in-memory port fakes.
- **E08-REQ-05 — Unified `DailyEntryRepository` Seam:** `DailyEntryRepository` and `DailyEntryRepositoryImpl` shall own all reads and atomic writes for both `daily_entries` and `period_logs`, removing `PeriodRepository` and `PeriodRepositoryImpl`.
- **E08-REQ-06 — Remove Shallow Calendar Join UseCases:** `GetDailyRecordUseCase` and `HasCalendarHistoryUseCase` shall be removed, with callers invoking `DailyEntryRepository` directly and test suites consolidated to one repository fake.
- **E08-REQ-07 — Localize `recentFoods()` Out of `FoodSearchViewModel`:** `FoodSearchViewModel` shall no longer inject `MealRepository` or run a whole-table meal scan; recent-food retrieval and macro scaling shall live inside `SearchFoodUseCase` (backed by a targeted query or repository method).
- **E08-REQ-08 — Remove 1-Line Pass-Through UseCases:** `DeleteMealEntryUseCase`, `GetMealEntriesByDateUseCase`, `RestoreMealEntryUseCase`, `GetWaterTotalUseCase`, `LogWaterUseCase`, `GetRecipesUseCase`, `DeleteRecipeUseCase`, and `LogoutUseCase` shall be removed, with ViewModels crossing `domain/repository/*` interfaces directly per amended `AD-1`/`AD-4` and `AppModule.kt` cleaned up.

## Story Coverage Matrix

| Story | Chunky Vertical Slice | Requirements Covered | Binding Invariants | OKRs Moved |
| --- | --- | --- | --- | --- |
| **S1** | Extract Settings backup, restore, import & export IO behind domain ports (`DataPortabilityViewModel`) | E08-REQ-01, E08-REQ-02, E08-REQ-03, E08-REQ-04 | INV-1, INV-2, INV-4, INV-5 | — |
| **S2** | Unify `PeriodRepository` into `DailyEntryRepository` & delete join UseCases | E08-REQ-05, E08-REQ-06 | INV-1, INV-2, INV-3, INV-5 | — |
| **S3** | Localize `recentFoods()` ranking & collapse 8 Nutrition/Session pass-through UseCases | E08-REQ-07, E08-REQ-08 | INV-1, INV-2, INV-3, INV-5 | — |

## Done when

- `SettingsFragment` has zero direct `data/` IO dependencies, `DataPortabilityViewModel` owns backup/restore/import/export orchestration, and `DataPortabilityViewModelTest` passes in JVM unit tests.
- `PeriodRepository`, `GetDailyRecordUseCase`, and `HasCalendarHistoryUseCase` are deleted and all Calendar/Daily Entry/Import callers and tests use `DailyEntryRepository`.
- `FoodSearchViewModel` no longer scans `MealRepository`, the 8 pass-through UseCases are deleted, and `./gradlew testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` passes with zero Nutrition, Calendar, or Settings regression.

## Boundaries

- Non-goal: No user-facing UI redesign (Dashboard UI hierarchy refactor stays in a separate future UX epic).
- Non-goal: No Room schema changes (`AppDatabase` stays at v5) and no changes to backup file format or CSV/JSON import schema.
- Non-goal: Do not merge Nutrition repositories into `DailyEntryRepository` (`AD-10` isolation remains strict).

## References

- parent — _bmad-output/initiative-mynotes/initiative-mynotes.md, section Requirements
- architecture — _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md, section Invariants & Rules
- agents — AGENTS.md, section Conventions that differ from defaults

## Notes

- Decision: (2026-12-15) Scoped to Candidates 1, 2, and 3 from the architecture review after confirming product scope remains bounded to two business areas (Health and Logs). Candidates 4 and 5 deferred as lower priority.
