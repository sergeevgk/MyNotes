---
id: 4
type: story
title: "Optimize Room Queries & Deduplicate Shared Dialogs/Helpers"
parent: epic-codebase-simplification-and-biometric-app-lock
covers: [E06-REQ-08, E06-REQ-09, E06-REQ-10]
okrs: []
invariants: [INV-1, INV-2, INV-3, INV-4]
context:
  - docs/codebase-simplification-plan.md
  - _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
after: [3]
refined: true
hitl: false
risk: medium
---

# Optimize Room Queries & Deduplicate Shared Dialogs/Helpers

## Description

Eliminate discarded post-write `SELECT` queries and whole-table Kotlin scans in Room repositories, batch recipe ingredient inserts in one `@Transaction`, and consolidate duplicated quantity dialogs, `RecipeIngredient` models, and UI/domain/backup helpers.

## Requirements

- **E06-REQ-08 — Unit-Returning Meal Writes:** `MealRepository` write methods shall return `Unit` without post-write `SELECT` queries, batching `LogRecipeUseCase` inserts via `logFoodEntries`.
- **E06-REQ-09 — Targeted SQL Queries:** `RecipeDao`, `MealDao`, and `WaterLogDao` shall replace whole-table Kotlin scans with targeted SQL queries for ID lookup, frequency counts, and date-bounded exports.
- **E06-REQ-10 — Shared Dialog & Helper Consolidation:** The codebase shall unify `LogFoodQuantityDialogFragment` and `RecipeIngredientQuantityDialogFragment` and deduplicate shared scroll, formatting, `RecipeIngredient`, backup, and settings helpers.

## Invariants & Boundaries

- Binding invariants: `INV-1` (Room v5 Schema Compatibility), `INV-2` (Pure Kotlin Domain), `INV-3` (Single DI Root & FTS5 Driver), `INV-4` (No Automated Emulator Runs)
- Must not change: `AppDatabase` v5 schema, FTS5 catalog search contract, and Nutrition/Notes domain isolation (`AD-10`).

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E06-REQ-08 | `deleteMealEntry`, `logQuickAdd`, `logFoodEntry`, `restoreMealEntry`, `LogRecipeUseCase` | All write paths return `Unit`; `LogRecipeUseCase` executes 1 `@Transaction` with 0 `SELECT`s | `./gradlew testDebugUnitTest` |
| E06-REQ-09 | Recipe ID lookup, food search frequency boost, date-bounded export | Targeted SQL queries return identical results without full-table Kotlin loads | `./gradlew testDebugUnitTest` |
| E06-REQ-10 | Food quantity modal, recipe ingredient modal, shared formatters & backup helpers | `RecipeIngredientQuantityDialogFragment` and duplicate XML removed; both flows compile and pass | `./gradlew :app:assembleDebug :app:assembleDebugAndroidTest` |

Verify: `./gradlew testDebugUnitTest` and `./gradlew :app:assembleDebug :app:assembleDebugAndroidTest` pass with zero behavioral regressions.

## References

- parent — _bmad-output/initiative-mynotes/tickets/epic-codebase-simplification-and-biometric-app-lock/epic-codebase-simplification-and-biometric-app-lock.md, section Requirements
- simplification-plan — docs/codebase-simplification-plan.md, section Phase 4
- architecture — _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md, section AD-2
