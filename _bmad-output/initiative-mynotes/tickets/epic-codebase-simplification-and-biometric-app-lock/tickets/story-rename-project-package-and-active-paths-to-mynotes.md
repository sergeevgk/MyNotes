---
id: 6
type: story
title: "Rename Project Package & Active Paths to MyNotes"
parent: epic-codebase-simplification-and-biometric-app-lock
covers: [E06-REQ-13, E06-REQ-14]
okrs: []
invariants: [INV-1, INV-3, INV-4]
context:
  - AGENTS.md
  - docs/codebase-simplification-plan.md
after: [5]
refined: true
hitl: false
risk: medium
---

# Rename Project Package & Active Paths to MyNotes

## Description

Rename all `com.example.myfoodtracker` packages, source directories, Gradle `namespace`/`applicationId`, `settings.gradle.kts` `rootProject.name`, `app/schemas/` directories, and active documentation paths to `mynotes`, while leaving archived documents untouched.

## Requirements

- **E06-REQ-13 — Package & Path Rename:** The codebase shall rename `com.example.myfoodtracker` packages, source directories, `app/schemas/` directories, and `applicationId`/`namespace` to `com.example.mynotes`.
- **E06-REQ-14 — Active Doc Path Sync:** Active project documents (`AGENTS.md`, `docs/`, `initiative-mynotes` specs) shall update `myfoodtracker` paths to `mynotes` while leaving archived documents untouched.

## Invariants & Boundaries

- Binding invariants: `INV-1` (Room v5 Schema Compatibility), `INV-3` (Single DI Root & FTS5 Driver), `INV-4` (No Automated Emulator Runs)
- Must not change: archived documents under `_bmad-output/archive/` and `_bmad-output/initiative-mynotes/archive-v6/`, or Room v5 schema contents (`4.json`, `5.json`, `1.json`).

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E06-REQ-13 | Rename packages, `app/schemas/com.example.mynotes.data.db.*`, and Gradle `namespace`/`applicationId` | All Kotlin/XML/Gradle files resolve `com.example.mynotes` and build cleanly | `./gradlew testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` |
| E06-REQ-14 | Search active docs (`AGENTS.md`, `docs/`, `_bmad-output/initiative-mynotes/`) vs archive | Active code/doc paths point to `mynotes`; archived files remain untouched | `Select-String` path check |

Verify: `./gradlew testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` passes with zero `com.example.myfoodtracker` references in `app/src/` or `app/build.gradle.kts`.

## References

- parent — _bmad-output/initiative-mynotes/tickets/epic-codebase-simplification-and-biometric-app-lock/epic-codebase-simplification-and-biometric-app-lock.md, section Requirements
- agents — AGENTS.md, section Where things are
- simplification-plan — docs/codebase-simplification-plan.md

## Notes

- Impact note: renaming `applicationId` from `com.example.myfoodtracker` to `com.example.mynotes` gives the APK a distinct Android package ID; existing device installs of `com.example.myfoodtracker` will install side-by-side and require SAF backup/restore to migrate local data.
- Impact note: `app/schemas/com.example.myfoodtracker.data.db.AppDatabase/` and `FoodCatalogDatabase/` must be renamed to `com.example.mynotes.data.db.*` so `MigrationTestHelper` and Room KSP schema export stay aligned.
