---
title: 'Lock Portrait Orientation, Clean Qualifiers & Freeze TalkBack'
type: refactor
ticket: 1
created: '2026-12-09'
status: built
baseline_revision: '9afa08f98ecb8b5d677f2c68dae5236d73d25ce0'
route: oneshot
route_source: auto
risk: low
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - docs/codebase-simplification-plan.md
  - _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E06-REQ-01, E06-REQ-02, INV-1, INV-4

**Problem:** `MainActivity` is not locked to portrait orientation, leaving unused landscape/width qualifier dimens (`values-land`, `values-w600dp`, `values-w1240dp`), dead `fab_margin`, rotation-only survival ceremony across `SettingsViewModel`/`SettingsFragment`/`DailyEntryBottomSheet`/`LogRecipeDialogFragment`, and 6 orphaned accessibility strings in `strings.xml`.

**Approach:** Add `android:screenOrientation="portrait"` and `tools:ignore="LockedOrientationActivity"` to `MainActivity`, delete the 3 unused qualifier `dimens.xml` files and `fab_margin` while keeping `values-sw600dp/dimens.xml`, strip explicit rotation-only survival plumbing (preserving `MainActivity.onSaveInstanceState(KEY_WAS_STOPPED)` and `DailyEntryViewModel.isDirty`), remove the 6 dead `a11y_*`/`cd_*` strings while keeping `CalendarAccessibilityFormatter` and icon `contentDescription` attributes intact, and remove the 4 obsolete `pendingSavePayload` unit tests in `SettingsViewModelTest`.

</frozen-after-approval>

## Implementation Notes

Selected `oneshot` route: low-risk mechanical cleanup adding/modifying fewer than 100 lines across manifest, resources, 4 UI/ViewModel classes, and 1 test file, with zero schema or domain changes.

- Locked `MainActivity` to portrait orientation (`android:screenOrientation="portrait"`, `tools:ignore="LockedOrientationActivity"`) in `app/src/main/AndroidManifest.xml`.
- Deleted `app/src/main/res/values-land/dimens.xml`, `values-w600dp/dimens.xml`, `values-w1240dp/dimens.xml` (and their now-empty directories) and removed dead `fab_margin` from `app/src/main/res/values/dimens.xml`, keeping `values-sw600dp/dimens.xml` intact.
- Removed `pendingSavePayload` / `setPendingSavePayload` / `consumePendingSavePayload` from `SettingsViewModel.kt`, holding the transient `ExportPayload?` directly in `SettingsFragment.kt`; removed `TAG_DATE_RANGE_PICKER` post-rotation listener re-attachment and duplicate-tag check in `SettingsFragment.kt` (kept `TAG_DATE_RANGE_PICKER` for `picker.show(...)`).
- Simplified `onStop()` and `onDismiss()` in `DailyEntryBottomSheet.kt` to call `commitAndNotifyIfNeeded()` directly (relying on `DailyEntryViewModel.isDirty`); removed `onSaveInstanceState` / `KEY_SELECTED_SLOT` from `LogRecipeDialogFragment.kt`. Preserved `MainActivity.onSaveInstanceState(KEY_WAS_STOPPED)`.
- Deleted the 6 orphaned accessibility strings (`a11y_recipe_item`, `a11y_recipe_log_row`, `a11y_settings_logout`, `a11y_logged_out`, `cd_daily_entry_period_switch`, `cd_daily_entry_note`) from `app/src/main/res/values/strings.xml`, preserving `CalendarAccessibilityFormatter` and existing icon `contentDescription` attributes.
- Removed the 4 obsolete `pendingSavePayload` unit tests, helper `payload`, and now-unused `ExportPayload` import from `SettingsViewModelTest.kt`.

## Plan Change Log

## Review Triage Log

- **Pass 1 (`quick`):** 0 high, 0 medium, 1 low, 0 false, 0 maybe-false.
  - `SettingsViewModel.kt:11` — unused `ExportPayload` import left behind after removing `pendingSavePayload` methods — **verdict: low**, **route: patch** — verified via `Select-String` that line 11 was the sole occurrence; removed the unused import.

## Verification

**Commands:**
- `.\gradlew.bat testDebugUnitTest` -- expected: all JVM unit tests pass with zero compilation or resource errors.
- `.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest` -- expected: debug APK and androidTest APK assemble cleanly with zero qualifier or missing-string errors.

**Manual checks (if no CLI):**
- On a physical Android device (per INV-4, no emulator), rotate the device on `MainActivity` and confirm the app stays locked to portrait orientation; trigger export in Settings and confirm SAF `CreateDocument` flow still writes the exported file; dismiss `DailyEntryBottomSheet` and confirm changes commit once.
