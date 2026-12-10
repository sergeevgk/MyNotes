---
id: 5
type: story
title: "Prune Obsolete Tests & Consolidate Retained Suites"
parent: epic-codebase-simplification-and-biometric-app-lock
covers: [E06-REQ-11, E06-REQ-12]
okrs: []
invariants: [INV-4]
context:
  - docs/codebase-simplification-plan.md
after: [4]
refined: true
hitl: true
risk: low
---

# Prune Obsolete Tests & Consolidate Retained Suites

## Description

Delete the 22 obsolete, template, pass-through, and mock-echo test files, rewrite `PasscodeAuthViewModelTest`, and trim duplicate/setter-echo tests in retained suites while preserving full coverage of business logic, migrations, FTS5, backup/restore, cycle prediction, and historical import. A person runs the final manual on-device checklist and `connectedDebugAndroidTest` on a physical Android 15+ device.

## Requirements

- **E06-REQ-11 — Obsolete Test Pruning:** The test suite shall delete the 22 obsolete, template, pass-through, and mock-echo test files and rewrite `PasscodeAuthViewModelTest`.
- **E06-REQ-12 — Retained Test Consolidation:** Retained test suites shall remove PBKDF2, rotation, setter-echo, and duplicate assertions while preserving coverage of core logic, migrations, FTS5, and backup/import.

## Invariants & Boundaries

- Binding invariants: `INV-4` (No Automated Emulator Runs)
- Must not change: retained coverage for `AppDatabaseMigrationTest`, `DailyEntryDaoTest`, `FoodCatalogFtsTest`, `RecipeDaoTest`, `CatalogCustomFoodPreserverTest`, `MainActivityBottomNavTest`, cycle prediction, backup/restore, and historical import.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E06-REQ-11 | 22 obsolete test files deleted; `PasscodeAuthViewModelTest` rewritten | `testDebugUnitTest` compiles and passes all retained JVM unit tests | `./gradlew testDebugUnitTest` |
| E06-REQ-12 | Retained suites trimmed; `androidTest` assembled and run on physical USB device | `:app:assembleDebugAndroidTest` succeeds; physical-device `connectedDebugAndroidTest` and manual checklist pass | `./gradlew :app:assembleDebugAndroidTest` + Manual physical-device run |

Verify: `./gradlew testDebugUnitTest` and `./gradlew :app:assembleDebug :app:assembleDebugAndroidTest` pass, and the developer completes the 6-item manual on-device verification checklist in `docs/codebase-simplification-plan.md`.

## References

- parent — _bmad-output/initiative-mynotes/tickets/epic-codebase-simplification-and-biometric-app-lock/epic-codebase-simplification-and-biometric-app-lock.md, section Requirements
- simplification-plan — docs/codebase-simplification-plan.md, section Phase 5 & Verification
