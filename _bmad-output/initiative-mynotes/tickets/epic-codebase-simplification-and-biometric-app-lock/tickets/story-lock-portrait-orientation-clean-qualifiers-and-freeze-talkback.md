---
id: 1
type: story
title: "Lock Portrait Orientation, Clean Qualifiers & Freeze TalkBack"
parent: epic-codebase-simplification-and-biometric-app-lock
covers: [E06-REQ-01, E06-REQ-02]
okrs: []
invariants: [INV-1, INV-4]
context:
  - docs/codebase-simplification-plan.md
  - _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md
after: []
refined: true
hitl: false
risk: low
---

# Lock Portrait Orientation, Clean Qualifiers & Freeze TalkBack

## Description

Lock `MainActivity` to portrait orientation, delete unused landscape/width qualifier dimens and `fab_margin`, remove rotation-only survival ceremony, and delete the 6 orphaned accessibility strings while freezing existing TalkBack support.

## Requirements

- **E06-REQ-01 — Portrait Lock & Qualifier Cleanup:** `MainActivity` shall declare `android:screenOrientation="portrait"` and remove unused `values-land`, `values-w600dp`, `values-w1240dp`, `fab_margin`, and rotation-only survival ceremony.
- **E06-REQ-02 — TalkBack Freeze:** `app/src/main/res/values/strings.xml` shall delete the 6 orphaned accessibility strings while keeping `CalendarAccessibilityFormatter` and existing icon `contentDescription` attributes.

## Invariants & Boundaries

- Binding invariants: `INV-1` (Room v5 Schema Compatibility), `INV-4` (No Automated Emulator Runs)
- Must not change: `values-sw600dp/dimens.xml`, `MainActivity.onSaveInstanceState(KEY_WAS_STOPPED)` process-death recovery, and `DailyEntryViewModel.isDirty` single-commit guard.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E06-REQ-01 | Inspect `AndroidManifest.xml`, deleted qualifier files, and rotation-stripped UI classes | Portrait lock set; `values-sw600dp/dimens.xml` and `KEY_WAS_STOPPED` preserved; build succeeds | `:app:assembleDebug` |
| E06-REQ-02 | Inspect `strings.xml` and `CalendarAccessibilityFormatter` | 6 orphaned `a11y_*`/`cd_*` strings removed; formatter intact; tests pass | `./gradlew testDebugUnitTest` |

Verify: `./gradlew testDebugUnitTest` and `./gradlew :app:assembleDebug :app:assembleDebugAndroidTest` pass with zero qualifier or string resource errors.

## References

- parent — _bmad-output/initiative-mynotes/tickets/epic-codebase-simplification-and-biometric-app-lock/epic-codebase-simplification-and-biometric-app-lock.md, section Requirements
- simplification-plan — docs/codebase-simplification-plan.md, section Phase 1
- experience — _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md, section Responsive & Platform
