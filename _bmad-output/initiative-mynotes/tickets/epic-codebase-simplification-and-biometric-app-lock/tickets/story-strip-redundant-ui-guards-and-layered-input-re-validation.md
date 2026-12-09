---
id: 3
type: story
title: "Strip Redundant UI Guards & Layered Input Re-Validation"
parent: epic-codebase-simplification-and-biometric-app-lock
covers: [E06-REQ-07]
okrs: []
invariants: [INV-2, INV-4]
context:
  - docs/codebase-simplification-plan.md
  - _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
after: [2]
refined: true
hitl: false
risk: medium
---

# Strip Redundant UI Guards & Layered Input Re-Validation

## Description

Remove useless synchronous `isAdded`/`_binding == null` guards, `ChildFragmentManager` pre-checks on `DailyEntryBottomSheet`, and 2x–4x input re-validation checks already enforced by XML controls or DB writers.

## Requirements

- **E06-REQ-07 — Sync Guard & Validation Removal:** Presentation and domain layers shall remove synchronous `isAdded`/`_binding` guards and redundant validation already enforced by XML controls or DB writers.

## Invariants & Boundaries

- Binding invariants: `INV-2` (Pure Kotlin Domain), `INV-4` (No Automated Emulator Runs)
- Must not change: `withEndAction` animator lifecycle guards in `DashboardFragment`, empty/`"."`/`"0"` and upper-bound numeric checks, and single-boundary validation in `SaveDailyRecordUseCase`, `SaveRecipeUseCase`, and `HistoricalImportParser`.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E06-REQ-07 (UI guards) | Synchronous click listeners, `viewLifecycleOwner` observers, and `CalendarFragment` sheet invocation | Redundant `isAdded`/`_binding`/`isStateSaved` guards removed; `withEndAction` guards retained | `:app:assembleDebug` |
| E06-REQ-07 (Validation) | Valid/boundary inputs on meal slots, custom foods, cycle baselines, date ranges, chips, and recipes | Single-boundary validation enforced; duplicate checks removed; unit tests pass | `./gradlew testDebugUnitTest` |

Verify: `./gradlew testDebugUnitTest` and `./gradlew :app:assembleDebug :app:assembleDebugAndroidTest` pass with zero validation regressions.

## References

- parent — _bmad-output/initiative-mynotes/tickets/epic-codebase-simplification-and-biometric-app-lock/epic-codebase-simplification-and-biometric-app-lock.md, section Requirements
- simplification-plan — docs/codebase-simplification-plan.md, section Phase 3
- architecture — _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md, section Invariants & Rules
