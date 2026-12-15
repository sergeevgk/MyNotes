---
id: 1
type: story
title: "Extract Settings IO Behind Domain Ports into DataPortabilityViewModel"
parent: epic-architecture-deepening-and-settings-io-ports
covers: [E08-REQ-01, E08-REQ-02, E08-REQ-03, E08-REQ-04]
okrs: []
invariants: [INV-1, INV-2, INV-4, INV-5]
context:
  - _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
  - AGENTS.md
  - app/src/main/java/com/example/mynotes/presentation/ui/settings/SettingsFragment.kt
  - app/src/main/java/com/example/mynotes/presentation/viewmodel/SettingsViewModel.kt
  - app/src/main/java/com/example/mynotes/data/backup/DatabaseBackupManager.kt
after: ["7.2"]
refined: true
hitl: false
risk: medium
---

# Extract Settings IO Behind Domain Ports into DataPortabilityViewModel

## Description

Extract Backup/Restore, Historical Import, and Log Export IO orchestration out of `SettingsFragment` (1,169 lines) into a dedicated `DataPortabilityViewModel` backed by narrow pure-Kotlin port interfaces in `domain/` implemented by adapters in `data/`. Keep `SettingsViewModel` focused on Profile, App Lock, and Cycle settings, and keep SAF `ActivityResultLauncher` pickers and `BiometricPrompt` in `SettingsFragment`.

## Requirements

- **E08-REQ-01 — Domain IO Ports for Data Portability:** `domain/` shall define narrow, pure-Kotlin port interfaces for database backup/restore, historical CSV/JSON import reading, and log export writing, implemented by adapters in `data/`.
- **E08-REQ-02 — Dedicated `DataPortabilityViewModel`:** `DataPortabilityViewModel` shall own the `Dispatchers.IO` coroutines, state transitions, and temp-file cleanup for Backup/Restore, Historical Import, and Log Export, leaving `SettingsViewModel` focused on Profile, App Lock, and Cycle settings.
- **E08-REQ-03 — Thin `SettingsFragment` Shell:** `SettingsFragment` shall retain only View Binding, SAF `ActivityResultLauncher` pickers, dialogs, and `BiometricPrompt`, with zero direct injection of `DatabaseBackupManager`, `HistoricalImportFileReader`, or `LogExportFileWriter`.
- **E08-REQ-04 — JVM Coverage of Portability State Machines:** JVM unit tests (`DataPortabilityViewModelTest`) shall verify backup prepare/save/failure/cleanup, restore validate/stage/abort/invalid, historical import preview/apply/error, and log export flows using in-memory port fakes.

## Invariants & Boundaries

- Binding invariants: `INV-1` (Room v5 Schema Compatibility), `INV-2` (Pure Kotlin Domain & Port Seams), `INV-4` (Portrait-Only, Frozen TalkBack & BiometricPrompt), `INV-5` (No Automated Emulator Runs).
- Must not change: `AppDatabase` version (v5), `BackupDatabaseUseCase` lockstep validation constants, backup file format, CSV/JSON import merge semantics (`AD-12`), or `WarmResumeLockGate` SAF exemption behavior (`AD-13`).
- Register `DataPortabilityViewModel` and data port bindings centrally in `AppModule.kt` (`AD-6`).

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E08-REQ-01 | Inspect `domain/` port files and imports | Zero `android.*` or `androidx.*` imports in `domain/`; adapters live in `data/` | Compile check + static import check |
| E08-REQ-02 / E08-REQ-04 | Run backup prepare -> save / cancel / fail; restore validate -> stage / abort / invalid; import preview -> apply; export | `DataPortabilityViewModel` transitions state deterministically and cleans up temp/staged files on cancel or error | JVM unit test (`DataPortabilityViewModelTest`) |
| E08-REQ-03 | Inspect `SettingsFragment` constructor / Koin injections | Zero `DatabaseBackupManager`, `HistoricalImportFileReader`, or `LogExportFileWriter` injections in `SettingsFragment` | Code inspection + `:app:assembleDebug` |
| Manual SAF smoke | Trigger Export, Backup, Restore, and Historical Import on a physical device | SAF pickers launch without triggering WarmResumeLockGate, files save/restore cleanly | Manual device test |

Verify: `./gradlew testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` passes, and manual device smoke check confirms SAF Backup/Restore, Historical Import, and Log Export behavior.

## References

- parent — _bmad-output/initiative-mynotes/tickets/epic-architecture-deepening-and-settings-io-ports/epic-architecture-deepening-and-settings-io-ports.md, section Requirements
- architecture — _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md, section Invariants & Rules
- agents — AGENTS.md, section Conventions that differ from defaults
