---
type: epic
title: "Codebase Simplification & Biometric App Lock"
parent: initiative-mynotes
covers: [R15]
okrs: []
invariants: [INV-1, INV-2, INV-3, INV-4]
sources:
  - _bmad-output/initiative-mynotes/initiative-mynotes.md
  - docs/codebase-simplification-plan.md
companions:
  - _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
  - _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md
  - _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md
after: []
refined: true
risk: high
---

# Codebase Simplification & Biometric App Lock

## Description

Execute the 5-phase simplification plan in `docs/codebase-simplification-plan.md` across `initiative-mynotes`: lock portrait orientation and freeze TalkBack support, replace custom 4-digit PIN/PBKDF2/lockout with Settings-configurable AndroidX `BiometricPrompt`, strip redundant UI guards and layered re-validation, optimize Room queries and deduplicate shared dialogs/helpers, and prune obsolete tests while preserving full business-logic coverage.

## Outcome

MyNotes runs portrait-only with OS-native `BiometricPrompt` App Lock, faster Room writes/queries/recipe logging, ~2,000+ fewer production LOC, and ~3,500+ fewer redundant test LOC with zero schema version bump.

## Invariants

- **INV-1 — Room v5 Schema Compatibility:** `AppDatabase` shall remain at `version = 5` with `exportSchema = true` and `BackupDatabaseUseCase` lockstep constants unchanged.
- **INV-2 — Pure Kotlin Domain:** `domain/` shall contain zero `android.*` or `androidx.*` imports (`BiometricPrompt` and `BiometricManager` stay in `presentation/ui/`).
- **INV-3 — Single DI Root & FTS5 Driver:** `AppModule.kt` shall remain the sole Koin module and retain `BundledSQLiteDriver()` on `FoodCatalogDatabase`.
- **INV-4 — No Automated Emulator Runs:** Verification shall use `testDebugUnitTest`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest`, deferring interactive UI checks to manual device testing.

## Requirements

- **E06-REQ-01 — Portrait Lock & Qualifier Cleanup:** `MainActivity` shall lock `android:screenOrientation="portrait"` and remove unused landscape/width qualifier dimens, `fab_margin`, and rotation-only survival ceremony.
- **E06-REQ-02 — TalkBack Freeze:** `app/src/main/res/values/strings.xml` shall delete the 6 orphaned accessibility strings while preserving `CalendarAccessibilityFormatter` and existing icon `contentDescription` attributes.
- **E06-REQ-03 — BiometricPrompt App Lock:** `PasscodeAuthFragment` shall authenticate via AndroidX `BiometricPrompt` (`BIOMETRIC_WEAK | DEVICE_CREDENTIAL`) with a minimal centered `Unlock` screen and back-to-minimize behavior.
- **E06-REQ-04 — Self-Healing Credential Fallback:** IF OS device credentials are unavailable when App Lock is enabled, THEN `PasscodeAuthViewModel` shall disable App Lock and unlock.
- **E06-REQ-05 — Settings Biometric Toggle:** `SettingsFragment` shall require `BIOMETRIC_SUCCESS` to enable App Lock and confirm via `BiometricPrompt` to disable App Lock.
- **E06-REQ-06 — Vestigial Auth & Legacy Removal:** The codebase shall delete the 16 obsolete PIN/PBKDF2/onboarding/legacy Kotlin files, 7 XML/drawable files, and unused repository/DAO/ViewModel methods.
- **E06-REQ-07 — Sync Guard & Validation Removal:** Presentation and domain layers shall remove synchronous `isAdded`/`_binding` guards and redundant validation already enforced by XML controls or DB writers.
- **E06-REQ-08 — Unit-Returning Meal Writes:** `MealRepository` write methods shall return `Unit` without post-write `SELECT` queries, batching `LogRecipeUseCase` inserts via `logFoodEntries`.
- **E06-REQ-09 — Targeted SQL Queries:** `RecipeDao`, `MealDao`, and `WaterLogDao` shall replace whole-table Kotlin scans with targeted SQL queries for ID lookup, frequency counts, and date-bounded exports.
- **E06-REQ-10 — Shared Dialog & Helper Consolidation:** The codebase shall unify `LogFoodQuantityDialogFragment` and `RecipeIngredientQuantityDialogFragment` and deduplicate shared scroll, formatting, `RecipeIngredient`, backup, and settings helpers.
- **E06-REQ-11 — Obsolete Test Pruning:** The test suite shall delete the 22 obsolete, template, pass-through, and mock-echo test files and rewrite `PasscodeAuthViewModelTest`.
- **E06-REQ-12 — Retained Test Consolidation:** Retained test suites shall remove PBKDF2, rotation, setter-echo, and duplicate assertions while preserving coverage of core logic, migrations, FTS5, and backup/import.
- **E06-REQ-13 — Package & Path Rename:** The codebase shall rename `com.example.myfoodtracker` packages, source directories, `app/schemas/` directories, and `applicationId`/`namespace` to `com.example.mynotes`.
- **E06-REQ-14 — Active Doc Path Sync:** Active project documents (`AGENTS.md`, `docs/`, `initiative-mynotes` specs) shall update `myfoodtracker` paths to `mynotes` while leaving archived documents untouched.

## Story Coverage Matrix

| Story | Chunky Vertical Slice | Requirements Covered | Binding Invariants | OKRs Moved |
| --- | --- | --- | --- | --- |
| **S1** | Portrait orientation lock, qualifier cleanup & TalkBack freeze | E06-REQ-01, E06-REQ-02 | INV-1, INV-4 | — |
| **S2** | AndroidX BiometricPrompt App Lock & vestigial code removal | E06-REQ-03, E06-REQ-04, E06-REQ-05, E06-REQ-06 | INV-1, INV-2, INV-3, INV-4 | — |
| **S3** | Redundant UI guards & layered input re-validation removal | E06-REQ-07 | INV-2, INV-4 | — |
| **S4** | Room query optimization & shared dialog/helper deduplication | E06-REQ-08, E06-REQ-09, E06-REQ-10 | INV-1, INV-2, INV-3, INV-4 | — |
| **S5** | Obsolete test pruning & retained suite consolidation | E06-REQ-11, E06-REQ-12 | INV-4 | — |
| **S6** | Project package, schema dir & active doc path rename (`myfoodtracker` -> `mynotes`) | E06-REQ-13, E06-REQ-14 | INV-1, INV-3, INV-4 | — |

## Done when

- All 5 phases build and pass `./gradlew testDebugUnitTest` and `./gradlew :app:assembleDebug :app:assembleDebugAndroidTest` with `AppDatabase` at `version = 5`.
- Custom 4-digit PIN/PBKDF2/lockout/onboarding files, redundant UI/validation layers, whole-table Kotlin scans, and 22 obsolete test files are removed.
- Physical Android 15+ device verification checklist (portrait lock, `BiometricPrompt` `OFF -> ON` / `ON -> OFF` / cold start / warm resume, and `connectedDebugAndroidTest`) passes.

## Boundaries

- Non-goal: Do not bump `AppDatabase` schema version or remove inert legacy SQLite columns (`users.passcode_hash`, `user_daily_goals`).
- Non-goal: Do not add new TalkBack formatters, rotation state-survival bundles, or Dashboard UI hierarchy redesign (Action item in `initiative-mynotes.md` for Epic 8).
- Non-goal: Do not modify archived documents under `_bmad-output/archive/` or `_bmad-output/initiative-mynotes/archive-v6/` during the `myfoodtracker` -> `mynotes` rename.

## References

- parent — _bmad-output/initiative-mynotes/initiative-mynotes.md, section Requirements
- simplification-plan — docs/codebase-simplification-plan.md
- architecture — _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md, section Invariants & Rules
- design — _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md, section Components
- experience — _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md, section Key Flows
