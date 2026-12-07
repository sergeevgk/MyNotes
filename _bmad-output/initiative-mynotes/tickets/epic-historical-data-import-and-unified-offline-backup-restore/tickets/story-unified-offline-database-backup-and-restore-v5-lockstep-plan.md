---
ticket: 2
status: done
type: feature
baseline_revision: ea25923a0f158df63d2e743ba28352b767a3c459
---

# Story 5.2: Unified Offline Database Backup & Restore (v5 Lockstep)

Status: done

<!-- Note: Validation is optional. Run validate-create-story for quality check before dev-story. -->

## Story

As a MyNotes user,
I want to export and restore a full local backup of my unified database (notes, cycles, profiles, and food tracking),
so that all my personal records remain portable and safe across device changes without cloud servers.

## Acceptance Criteria

1. **Given** `AppDatabase` is at version 5 (`app/schemas/.../AppDatabase/5.json`) with `daily_entries`, `period_logs`, and all 7 preserved Nutrition/Profile tables (`meals`, `foods`, `users`, `user_daily_goals`, `water_logs`, `recipes`, `recipe_ingredients`)
   **When** `BackupDatabaseUseCase` and `DatabaseBackupManager` / `PendingRestoreApplier` are verified in lockstep with `AppDatabase` v5 (`AD-9`) and format v2 custom food serving units (`catalog_food_serving_units` в†’ `myfoodtracker_custom_serving_units`, `ACTION-2` / `5.2-F1`)
   **Then** `BackupDatabaseUseCase.EXPECTED_USER_VERSION == 5`, `BackupDatabaseUseCase.REQUIRED_TABLES` enforces all 9 v5 tables (including `daily_entries` and `period_logs`), `BackupDatabaseUseCase.FORMAT_VERSION == 2` (`SUPPORTED_FORMAT_VERSIONS == listOf(1, 2)`), and `DatabaseBackupManager` + `PendingRestoreApplier` round-trip all 9 `AppDatabase` tables plus custom foods, nutrients, and `catalog_food_serving_units` cleanly without orphaned relationships.
2. **When** the user taps `Create Backup` in `Settings & Data` (`SettingsFragment`)
   **Then** `warmResumeLockGate.markExternalPickerLaunched()` is called before launching Android SAF `CreateDocument` (exempting the picker from warm-resume passcode lock, with `clearExternalPickerExemption()` on launch failure), writing a timestamped unified local backup archive (`myfoodtracker_backup_<yyyy-MM-dd>.db`, WAL-checkpointed and converted to rollback journal so no sidecar data is lost), showing calm confirmation feedback with TalkBack announcement on success, and cleaning up cache silently with zero error if the user cancels the picker.
3. **When** the user taps `Restore Backup` in `Settings & Data`
   **Then** `warmResumeLockGate.markExternalPickerLaunched()` is called before launching Android SAF `OpenDocument` (cancelling returns silently with zero DB writes and no error), and after validating the selected file, `SettingsFragment` displays the `{colors.danger}` warning dialog (`ThemeOverlay.MyNotes.AlertDialog`, `"Restoring a database backup will overwrite all current local logs. Proceed?"` with `[Cancel]` and `@color/danger`-tinted `[Overwrite & Restore]`), surviving screen rotation via retained `SettingsViewModel.restoreState`.
4. **When** the user confirms `[Overwrite & Restore]` and restarts the app
   **Then** the staged restore atomically replaces the local Room database (`meals_database` + sidecars deleted before atomic rename) and re-inserts custom foods, nutrients, and `catalog_food_serving_units` while remapping `recipe_ingredients.catalog_food_id` links without orphaned relationships;
   **And** `PendingRestoreApplier` clears ONLY session/lockout keys (`remembered_profile_id` and `lockout_*`) from `auth_session_prefs` вЂ” **never** wiping `CyclePreferencesStore` (`cycle_baseline_*`, `cycle_included_anomaly_dates`) or `PasscodeLockStore`;
   **And** post-Koin startup in `MainApplication` invokes `PruneStaleAnomalyOverridesUseCase` to prune stale anomaly overrides in `CyclePreferencesStore` whose cycle start dates no longer exist among anomalous cycles in the restored `period_logs` (`AD-11`), so restored records immediately reflect accurately across `Calendar / Notes`, `Nutrition`, and `Settings & Data`.
5. **And** cancelling the overwrite confirmation dialog, restart dialog, or SAF picker leaves existing local data completely untouched and discards any cached/staged restore artifacts;
   **And** corrupt, truncated, non-SQLite, missing-table, or schema-incompatible (e.g., v4) backup files abort with **zero DB writes** and display an inline `{colors.danger}` (`@color/danger`) error inside the Backup & Restore card (`tv_backup_restore_error`, surviving rotation, with TalkBack announcement).
6. **And** the Backup & Restore card in `Settings & Data` uses warm MyNotes surface/hairline/ink tokens (`UX-DR10`), preserves all existing Nutrition/Settings flows with zero regression, and JVM unit tests in `testDebugUnitTest` cover v5 lockstep validation (all 9 tables, v4 rejection, format v1/v2), `PruneStaleAnomalyOverridesUseCase`, selective SharedPreferences session/lockout cleanup, and `SettingsViewModel` backup/restore state transitions.

## Tasks / Subtasks

- [x] Task 1: Domain UseCase for Post-Restore Stale Anomaly Override Pruning (`AD-1`, `AD-4`, `AD-11`) (AC: #4)
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/usecase/PruneStaleAnomalyOverridesUseCase.kt` (pure Kotlin, zero Android/Room imports):
    - Inject `predictCyclesUseCase: PredictCyclesUseCase` and `cyclePreferencesStore: CyclePreferencesStore`.
    - Implement `operator fun invoke()`:
      - Runs `val prediction = predictCyclesUseCase()`.
      - Computes `val validAnomalyStartDates = prediction.completedCycles.filter { it.isAnomaly }.map { it.startDate }.toSet()`.
      - Calls `cyclePreferencesStore.pruneStaleAnomalyOverrides(validAnomalyStartDates)`.
  - [x] Register `factory { PruneStaleAnomalyOverridesUseCase(get(), get()) }` in `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt` (`AD-6`).

- [x] Task 2: Fix `PendingRestoreApplier` SharedPreferences Wipe & Wire Post-Restore Pruning in `MainApplication` (AC: #1, #4)
  - [x] Update `app/src/main/java/com/example/myfoodtracker/data/local/SharedPrefsPasscodeAttemptTracker.kt`:
    - Expose a public constant `const val LOCKOUT_KEY_PREFIX = "lockout_"` (or `internal`) so `PendingRestoreApplier` clears lockout keys without duplicating magic strings.
  - [x] Update `app/src/main/java/com/example/myfoodtracker/data/backup/PendingRestoreApplier.kt`:
    - **CRITICAL FIX**: Replace `clearRememberedSession()`'s destructive `prefs.edit().clear().commit()` вЂ” which currently wipes `CyclePreferencesStore` (`cycle_baseline_length_days`, `cycle_baseline_period_duration_days`, `cycle_included_anomaly_dates`) and `PasscodeLockStore` (`passcode_lock_enabled`, `passcode_locked_profile_id`) because all four stores share `SharedPrefsSessionStorage.PREFS_NAME` (`auth_session_prefs`)!
    - Extract a pure-JVM-testable helper (e.g., `internal fun clearSessionAndLockoutPrefs(prefs: SharedPreferences)`):
      - Calls `SharedPrefsSessionStorage(prefs).clear()` (removes `remembered_profile_id` with `commit()`).
      - Removes every key in `prefs.all.keys` starting with `SharedPrefsPasscodeAttemptTracker.LOCKOUT_KEY_PREFIX` (`"lockout_"`) with `commit()`.
      - Leaves `cycle_baseline_length_days`, `cycle_baseline_period_duration_days`, `cycle_included_anomaly_dates`, `passcode_lock_enabled`, and `passcode_locked_profile_id` intact (note: `PasscodeAuthViewModel.loadProfiles()` lines 71вЂ“79 already guard against permanent lockout if a restored DB has an empty `passcode_hash`).
  - [x] Update `app/src/main/java/com/example/myfoodtracker/MainApplication.kt`:
    - Inside `if (restoredCustomFoods != null)`, after `restoreApplier.applyCustomFoods(...)`, invoke `koinApplication.koin.get<PruneStaleAnomalyOverridesUseCase>()()` in its own `try / catch (e: Exception)` block (logging with `Log.e(LOG_TAG, ...)` so a pruning error can never crash cold start or prevent custom food restoration).
  - [x] Clean up stale comment in `app/src/main/java/com/example/myfoodtracker/domain/usecase/BackupDatabaseUseCase.kt` line 47 (remove reference to `fallbackToDestructiveMigration()` since Story 2.1 removed it; `EXPECTED_USER_VERSION = 5`, `REQUIRED_TABLES`, `FORMAT_VERSION = 2`, and `SERVING_UNITS_TABLE` are already in lockstep).

- [x] Task 3: Warm MyNotes Styling, `{colors.danger}` Warning Dialog & Inline Error in Settings (`UX-DR10`) (AC: #2, #3, #5, #6)
  - [x] Update `app/src/main/res/values/strings.xml`:
    - `settings_backup_description`: `"Create a full local copy of your database (notes, cycles, profiles, and nutrition logs), or restore one from a backup file. Everything stays on this device."`
    - `settings_backup_button`: `"Create Backup"`
    - `settings_restore_button`: `"Restore Backup"`
    - `restore_confirm_message`: `"Restoring a database backup will overwrite all current local logs. Proceed?"` (exact AC #3 copy)
    - `restore_restart_message`: `"MyNotes must restart to apply the restored data. Restart now?"`
    - `restore_error_not_a_database`: `"The selected file is not a MyNotes backup"`
  - [x] Update `app/src/main/res/layout/fragment_settings.xml`:
    - Give the Backup & Restore `MaterialCardView` `android:id="@+id/card_backup_restore"` and align it with `UX-DR10` warm MyNotes tokens (matching `card_cycle_settings` and `card_historical_import`):
      - `app:cardBackgroundColor="@color/surface_raised"`, `app:cardCornerRadius="@dimen/radius_card_medium"`, `app:cardElevation="1dp"`, `app:strokeColor="@color/border_hairline"`, `app:strokeWidth="1dp"`.
      - `tv_backup_section_title`: `textColor="@color/ink_primary"`, `textSize="16sp"`, `textStyle="bold"`.
      - `tv_backup_description`: `textColor="@color/ink_secondary"`, `textSize="13sp"`.
    - Add inline error `TextView` (`android:id="@+id/tv_backup_restore_error"`, `android:textColor="@color/danger"`, `android:textSize="13sp"`, `android:visibility="gone"`, `android:layout_marginTop="@dimen/margin_small"`) between `tv_backup_description` and `btn_backup_database`.
    - Style `btn_backup_database` (`app:backgroundTint="@color/period_confirmed"`, `android:textColor="@color/period_confirmed_ink"`, `minHeight="@dimen/min_touch_target"`) and `btn_restore_database` (`OutlinedButton`, `android:textColor="@color/period_confirmed"`, `app:strokeColor="@color/period_confirmed"`, `minHeight="@dimen/min_touch_target"`).
    - Keep all existing view IDs (`tv_backup_section_title`, `tv_backup_description`, `btn_backup_database`, `btn_restore_database`) and every other Settings card untouched.
  - [x] Update `app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/SettingsFragment.kt`:
    - Observe `viewModel.backupState` with `viewLifecycleOwner` and expand the `viewModel.restoreState` observer so inline `@color/danger` errors are rendered in `binding.tvBackupRestoreError`:
      - `RestoreState.Invalid(reason)` / `RestoreState.Error(reason)` в†’ show `getString(restoreErrorString(reason))` in `binding.tvBackupRestoreError` (`View.VISIBLE`).
      - `BackupState.Error(reason)` в†’ show mapped error message in `binding.tvBackupRestoreError` (`View.VISIBLE`).
      - `BackupState.Preparing` / `BackupState.Saved` / `RestoreState.Validating` / `RestoreState.ConfirmRequired` / `RestoreState.Staged` в†’ hide `binding.tvBackupRestoreError` (`View.GONE`).
      - Clearing/cancelling (`BackupState.Idle` + `RestoreState.Idle`) в†’ hide `binding.tvBackupRestoreError` (`View.GONE`).
    - In `showRestoreError(reason)` (and backup/restore I/O catch blocks): announce error for TalkBack via `binding.root.announceForAccessibility(...)` and let the retained `restoreState`/`backupState` render `binding.tvBackupRestoreError` inline (avoid duplicate Snackbar + inline error noise; keep `Snackbar` for `showBackupSuccess`).
    - Update `showRestoreConfirmDialog(candidateName)`:
      - Use `MaterialAlertDialogBuilder(requireContext(), R.style.ThemeOverlay_MyNotes_AlertDialog)`.
      - Tint `[Overwrite & Restore]` positive button with `ContextCompat.getColor(requireContext(), R.color.danger)`.
      - On `[Overwrite & Restore]` click, call `stageRestore()` (do **not** call `viewModel.confirmRestore()` before `backupManager.stageRestore(...)` completes вЂ” let `stageRestore()` call `viewModel.confirmRestore()` only after staging succeeds so `RestoreState.Staged` is never emitted prematurely before disk sync completes, and on staging failure `viewModel.onRestoreFailed(BackupErrorReason.IO_ERROR)` displays the inline `@color/danger` error cleanly).
    - Update `showRestartDialog()`:
      - Use `MaterialAlertDialogBuilder(requireContext(), R.style.ThemeOverlay_MyNotes_AlertDialog)`.
      - Tint `[Restart now]` positive button with `ContextCompat.getColor(requireContext(), R.color.danger)`.
    - Preserve `warmResumeLockGate.markExternalPickerLaunched()` / `clearExternalPickerExemption()` on both `startBackup()` and `launchRestorePicker()`, and preserve `dismissRestoreDialog()` in `onDestroyView()` (`AD-5`).

- [x] Task 4: Unit Tests, Lockstep Regression Guards & Build Verification (AC: #1..#6)
  - [x] Update `app/src/test/java/com/example/myfoodtracker/domain/usecase/BackupDatabaseUseCaseTest.kt`:
    - Add explicit v5 lockstep assertions:
      - `expectedUserVersion_isFive()` (`assertEquals(5, BackupDatabaseUseCase.EXPECTED_USER_VERSION)`)
      - `requiredTables_containAllNineAppDatabaseV5Tables()` (explicitly asserts `meals`, `foods`, `users`, `user_daily_goals`, `water_logs`, `recipes`, `recipe_ingredients`, `daily_entries`, `period_logs`)
      - `v4Backup_returnsSchemaVersionMismatch()` (`declaredUserVersion = 4, actualUserVersion = 4` в†’ `SCHEMA_VERSION_MISMATCH`)
      - `missingDailyEntries_returnsMissingTables()` and `missingPeriodLogs_returnsMissingTables()`
      - `formatVersion_isTwoAndIncludesServingUnitsTableConstant()` (`FORMAT_VERSION == 2`, `SERVING_UNITS_TABLE == "myfoodtracker_custom_serving_units"`, `SUPPORTED_FORMAT_VERSIONS == listOf(1, 2)`)
  - [x] Create `app/src/test/java/com/example/myfoodtracker/domain/usecase/PruneStaleAnomalyOverridesUseCaseTest.kt`:
    - Prunes stale anomaly start dates that no longer exist in restored `period_logs`.
    - Retains anomaly start dates that still exist as anomalous cycles in restored `period_logs`.
    - Prunes all overrides when restored `period_logs` is empty (or has no anomalous cycles).
    - Preserves `baselineCycleLength` and `baselinePeriodDuration` untouched.
  - [x] Create `app/src/test/java/com/example/myfoodtracker/data/backup/PendingRestoreSessionCleanupTest.kt`:
    - Uses an in-memory fake `SharedPreferences` (matching `SharedPrefsCyclePreferencesStoreTest` pattern вЂ” pure JVM, no Robolectric) populated with `remembered_profile_id`, `lockout_user1_count`, `lockout_user1_last_failure_at`, `passcode_lock_enabled`, `passcode_locked_profile_id`, `cycle_baseline_length_days`, `cycle_baseline_period_duration_days`, and `cycle_included_anomaly_dates`.
    - Verifies `clearSessionAndLockoutPrefs(prefs)` removes `remembered_profile_id` and all `lockout_*` keys while **preserving** `cycle_baseline_*`, `cycle_included_anomaly_dates`, and `passcode_lock_*`.
  - [x] Verify all existing tests in `SettingsViewModelTest.kt`, `RecipeIngredientLinkRemapperTest.kt`, and `SharedPrefsCyclePreferencesStoreTest.kt` remain green without regression.
  - [x] Run `.\gradlew.bat testDebugUnitTest compileDebugSources :app:assembleDebug :app:assembleDebugAndroidTest` and verify all tests pass with zero errors.
  - [x] Update `_bmad-output/initiative-mynotes/archive-v6/sprint-status.yaml` action item (`Preserve custom food serving units (catalog_food_serving_units) in backup format (deferred 5.2-F1)`) to `done` once verified.
  - [x] Document explicit manual on-device testing checklist in Completion Notes (no Android emulator execution per workspace policy).

### Review Findings

- [x] [Review][Patch] Dismiss restore confirmation dialog in `stageRestore()` and guard against double-tap (`WindowLeaked` + overlapping dialog + double-tap wiping staged restore) [app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/SettingsFragment.kt:542-584]
- [x] [Review][Patch] Consolidate `backupState` and `restoreState` inline error rendering into a single `renderBackupRestoreError()` helper so `BackupState.Error` survives rotation [app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/SettingsFragment.kt:326-359]
- [x] [Review][Patch] Dismiss any open `restoreDialog` in `RestoreState.Invalid` and `RestoreState.Error` observer branches [app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/SettingsFragment.kt:350-353]
- [x] [Review][Patch] Add `isAdded && _binding != null` guards to `showBackupRestoreError()`, `showRestoreError()`, and catch-block `announceForAccessibility()` calls [app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/SettingsFragment.kt:475-648]
- [x] [Review][Patch] Remove dead `SettingsViewModel.onRestoreStaged()` method and its unit test superseded by `confirmRestore()` [app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/SettingsViewModel.kt:536]
- [x] [Review][Patch] Remove orphaned string resources `backup_error_prepare`, `backup_error_write`, `backup_error_read` [app/src/main/res/values/strings.xml:249-251]
- [x] [Review][Patch] Fix inaccurate KDoc on `PendingRestoreApplier.clearRememberedSession()` stating `commit()` runs before process kill (it runs at cold start) [app/src/main/java/com/example/myfoodtracker/data/backup/PendingRestoreApplier.kt:390]
- [x] [Review][Patch] Strengthen `PruneStaleAnomalyOverridesUseCaseTest` (seed `storedIncludedAnomalyStartDates` in retention test, assert resulting stored set, and add normal-length cycle pruning test) [app/src/test/java/com/example/myfoodtracker/domain/usecase/PruneStaleAnomalyOverridesUseCaseTest.kt:769-816]
- [x] [Review][Defer] `PasscodeAuthViewModel.loadProfiles()` edge case when restored DB has a hashless profile matching `passcode_locked_profile_id` alongside another hashed profile [app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/PasscodeAuthViewModel.kt:65-79] вЂ” deferred, pre-existing

## Dev Notes

### Why This Story Exists (Current Codebase State vs. Remaining Gaps)
A thorough audit of the existing codebase revealed that significant backup/restore infrastructure was already built in earlier milestones (Stories 5.2, 6.2, 6.3, and 2.1):
- **Already implemented & in lockstep (DO NOT rewrite):**
  - `BackupDatabaseUseCase.kt` already has `EXPECTED_USER_VERSION = 5`, `FORMAT_VERSION = 2`, `SUPPORTED_FORMAT_VERSIONS = listOf(1, 2)`, `SERVING_UNITS_TABLE = "myfoodtracker_custom_serving_units"`, and all 9 `AppDatabase` v5 tables in `REQUIRED_TABLES` (verified 1:1 against `app/schemas/com.example.myfoodtracker.data.db.AppDatabase/5.json`).
  - `DatabaseBackupManager.kt` already WAL-checkpoints `meals_database`, converts the copy to `PRAGMA journal_mode = DELETE`, appends `myfoodtracker_backup_meta`, `myfoodtracker_custom_foods` (with `source_catalog_id`), and `myfoodtracker_custom_serving_units` (`catalog_food_serving_units` rows, resolving `5.2-F1` / `ACTION-2`), streams to SAF `CreateDocument`, validates restore candidates via `BackupDatabaseUseCase`, and durably stages candidates in `filesDir/pending_restore/` (excluded from Android auto-backup in `backup_rules.xml` & `data_extraction_rules.xml`).
  - `PendingRestoreApplier.kt` already strips the 3 backup-only tables, deletes old DB + sidecars (`context.deleteDatabase`), atomically renames the restored DB into place, re-inserts custom foods + nutrients + serving units via `FoodCatalogDao.replaceCustomFoods`, and remaps `recipe_ingredients.catalog_food_id` via `RecipeIngredientLinkRemapper`.
- **Critical bugs & unmet Story 5.2 / UX / AD-11 requirements that THIS story fixes:**
  1. **CRITICAL BUG in `PendingRestoreApplier.clearRememberedSession()` (line 381):** Currently calls `prefs.edit().clear().commit()` on `SharedPrefsSessionStorage.PREFS_NAME` (`auth_session_prefs`). Because `SharedPrefsCyclePreferencesStore`, `SharedPrefsPasscodeLockStore`, `SharedPrefsPasscodeAttemptTracker`, and `SharedPrefsSessionStorage` ALL share that exact same `SharedPreferences` file (`AppModule.kt:130-152`), `.clear()` **silently wipes** the user's `cycle_baseline_length_days`, `cycle_baseline_period_duration_days`, `cycle_included_anomaly_dates`, and `passcode_lock_enabled` on every restore! Fix by selectively removing ONLY `remembered_profile_id` and `lockout_*` keys.
  2. **Missing post-restore stale anomaly override pruning (`AD-11` / AC #4):** `MainApplication.onCreate()` runs `applyCustomFoods` after a restore, but never calls `CyclePreferencesStore.pruneStaleAnomalyOverrides(...)`. Add `PruneStaleAnomalyOverridesUseCase` (`domain/usecase/`) and invoke it post-Koin in `MainApplication.onCreate()` when `restoredCustomFoods != null`.
  3. **Missing inline `{colors.danger}` error & warm MyNotes styling (`UX-DR10` / AC #2, #3, #5):**
     - `fragment_settings.xml`'s Backup & Restore card still uses legacy Nutrition styling (`@color/surface_card_bg`, `@color/primary_forest`, `strokeWidth="0dp"`) and has no inline `@color/danger` error `TextView`.
     - `SettingsFragment.showRestoreError()` only shows a transient `Snackbar` instead of an inline `@color/danger` error in the Backup & Restore card.
     - `showRestoreConfirmDialog()` and `showRestartDialog()` do not use `R.style.ThemeOverlay_MyNotes_AlertDialog`, do not tint their destructive positive buttons with `@color/danger`, and `restore_confirm_message` says `"your current local logs"` instead of AC #3's `"all current local logs"`.
     - `SettingsFragment.showRestoreConfirmDialog()` calls `viewModel.confirmRestore()` *before* `stageRestore()` runs, emitting `RestoreState.Staged` prematurely before the file is written/synced to disk.
     - Button labels say `"Backup Database"` / `"Restore Database"` instead of AC #2/#3's `"Create Backup"` / `"Restore Backup"`.
  4. **Missing v5 lockstep unit test coverage:** `BackupDatabaseUseCaseTest.kt` has no explicit tests locking `EXPECTED_USER_VERSION == 5`, `daily_entries`/`period_logs` in `REQUIRED_TABLES`, v4 rejection, or `FORMAT_VERSION == 2` / `SERVING_UNITS_TABLE`.

### Architecture Compliance & Guardrails
- **AD-1 (Clean Architecture Layer Boundaries):**
  - `PruneStaleAnomalyOverridesUseCase` lives in `domain/usecase/` with zero Android/Room imports.
  - `SettingsViewModel` remains Context/Uri/File-free вЂ” `SettingsFragment` performs SAF I/O via `DatabaseBackupManager` and maps `BackupErrorReason` to `strings.xml` resources.
- **AD-2 (Synchronous Room Access):**
  - `BackupDatabaseUseCase`, `DatabaseBackupManager`, `PendingRestoreApplier`, and `PruneStaleAnomalyOverridesUseCase` remain synchronous (no coroutines/`suspend` needed; `AppDatabase` uses `.allowMainThreadQueries()`).
- **AD-4 & AD-6 (UseCase Factory & Centralized Koin DI):**
  - `PruneStaleAnomalyOverridesUseCase` exposes `operator fun invoke()` and is registered as `factory` in `AppModule.kt`.
  - `PendingRestoreApplier` remains instantiated directly in `MainApplication.onCreate()` before `startKoin` (`AD-6` lifecycle exception).
- **AD-5 (Fragment View Binding Lifecycle Safety):**
  - Observe `viewModel.backupState` and `viewModel.restoreState` with `viewLifecycleOwner`; keep `dismissRestoreDialog()` in `onDestroyView()`.
- **AD-9 (Unified `AppDatabase` v5 Lockstep):**
  - Do **NOT** bump `AppDatabase` version (stays v5) and do **NOT** re-introduce `fallbackToDestructiveMigration()`.
- **AD-10 (Nutrition Isolation):**
  - Do **NOT** modify Nutrition DAOs, entities, UseCases, or `DashboardFragment`.
- **AD-11 (Single Cycle Prediction Source of Truth & Stale Override Pruning):**
  - `PruneStaleAnomalyOverridesUseCase` delegates cycle reconstruction and anomaly detection to `PredictCyclesUseCase` вЂ” never duplicate span/anomaly math in `MainApplication` or `PendingRestoreApplier`.
- **AD-13 / Warm-Resume Passcode Exemption:**
  - Preserve `warmResumeLockGate.markExternalPickerLaunched()` and `clearExternalPickerExemption()` on both `Create Backup` and `Restore Backup` SAF launchers.
  - Preserve `PasscodeAuthViewModel.loadProfiles()`'s empty-hash lockout guard (lines 71вЂ“79) so restoring a DB without a passcode hash while `passcode_lock_enabled == true` never locks the user out.

### Existing Files to Touch (Current State -> Changes -> Preserved Behaviors)

1. `app/src/main/java/com/example/myfoodtracker/data/local/SharedPrefsPasscodeAttemptTracker.kt` (**UPDATE**):
   - **Current state:** Defines `private companion object { const val COUNT_KEY_PREFIX = "lockout_" ... }`.
   - **What changes:** Expose `const val LOCKOUT_KEY_PREFIX = "lockout_"` on `companion object` (reused by `COUNT_KEY_PREFIX`/`LAST_FAILURE_KEY_PREFIX` and `PendingRestoreApplier`).
   - **Preserve:** All lockout tracking keys and behavior.
2. `app/src/main/java/com/example/myfoodtracker/data/backup/PendingRestoreApplier.kt` (**UPDATE**):
   - **Current state:** `clearRememberedSession()` calls `prefs.edit().clear().commit()` on `auth_session_prefs`.
   - **What changes:** Replace `.clear()` with `internal fun clearSessionAndLockoutPrefs(prefs: SharedPreferences)` removing only `remembered_profile_id` (via `SharedPrefsSessionStorage(prefs).clear()`) and `lockout_*` keys with `commit()`.
   - **Preserve:** Staged DB validation, table drop (`META_TABLE`, `CUSTOM_FOODS_TABLE`, `SERVING_UNITS_TABLE`), `context.deleteDatabase` + atomic rename, custom food + serving unit restore, and `RecipeIngredientLinkRemapper`.
3. `app/src/main/java/com/example/myfoodtracker/MainApplication.kt` (**UPDATE**):
   - **Current state:** Calls `restoreApplier.applyPendingDatabaseSwap()` before `startKoin`, then calls `restoreApplier.applyCustomFoods(...)` post-Koin when `restoredCustomFoods != null`.
   - **What changes:** After `applyCustomFoods(...)` inside `if (restoredCustomFoods != null)`, invoke `koinApplication.koin.get<PruneStaleAnomalyOverridesUseCase>()()` in its own `try/catch` block.
   - **Preserve:** Normal cold-start path never opens `FoodCatalogDatabase` or runs restore logic when `restoredCustomFoods == null`.
4. `app/src/main/java/com/example/myfoodtracker/domain/usecase/BackupDatabaseUseCase.kt` (**UPDATE вЂ” comment only**):
   - **Current state:** Already at `EXPECTED_USER_VERSION = 5`, `FORMAT_VERSION = 2`, all 9 `REQUIRED_TABLES`. Line 47 comment still mentions `fallbackToDestructiveMigration()`.
   - **What changes:** Update line 47 comment to accurately reflect explicit non-destructive migrations (`AppDatabaseMigrations.ALL`).
   - **Preserve:** All validation rules, check order, constants, and `backupFileName` format (`myfoodtracker_backup_<yyyy-MM-dd>.db`).
5. `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt` (**UPDATE**):
   - **Current state:** Registers `PredictCyclesUseCase`, `CyclePreferencesStore`, `BackupDatabaseUseCase`, `DatabaseBackupManager`.
   - **What changes:** Register `factory { PruneStaleAnomalyOverridesUseCase(get(), get()) }`.
   - **Preserve:** All existing Koin bindings and `SettingsViewModel` constructor signature.
6. `app/src/main/res/layout/fragment_settings.xml` & `app/src/main/res/values/strings.xml` (**UPDATE**):
   - **Current state:** Backup & Restore card uses legacy Nutrition card styling and has no inline error `TextView`; strings use `"Backup Database"` / `"Restore Database"` / `"your current local logs"`.
   - **What changes:** Style `card_backup_restore` with warm MyNotes tokens (`@color/surface_raised`, `@color/border_hairline`, `@color/ink_primary`, `@color/ink_secondary`, `@color/period_confirmed`), add `tv_backup_restore_error` (`@color/danger`, `visibility="gone"`), update button/dialog/error strings to exact MyNotes AC copy.
   - **Preserve:** All existing view IDs and every other Settings card untouched.
7. `app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/SettingsFragment.kt` (**UPDATE**):
   - **Current state:** Observes `viewModel.restoreState` only for dialogs; shows restore errors via Snackbar; dialogs use default builder without `@color/danger` button tint; calls `viewModel.confirmRestore()` before `stageRestore()`.
   - **What changes:** Observe `viewModel.backupState` + `viewModel.restoreState` to render/clear `binding.tvBackupRestoreError` inline in `@color/danger`; use `R.style.ThemeOverlay_MyNotes_AlertDialog` and `@color/danger` positive button tint on `showRestoreConfirmDialog` and `showRestartDialog`; move `viewModel.confirmRestore()` into `stageRestore()` after staging succeeds. Note: for `BackupState.Error`, distinguish prepare vs write error text (e.g., track or show `backup_error_write` / `backup_error_prepare` consistently вЂ” `SettingsViewModel` already exposes `BackupState.Error(reason)` so keeping a single clear error or mapping `BackupErrorReason` cleanly avoids changing `SettingsViewModel`'s public API tested by `SettingsViewModelTest`).
   - **Preserve:** All existing SAF launchers, `warmResumeLockGate` calls, `resolveDisplayName`, `showBackupSuccess`, `dismissRestoreDialog()` in `onDestroyView()`, and all other Settings sections.
8. `app/src/test/java/com/example/myfoodtracker/domain/usecase/BackupDatabaseUseCaseTest.kt` (**UPDATE**):
   - **Current state:** Tests checks 1вЂ“8 using generic values (`3`, `"water_logs"`).
   - **What changes:** Add explicit v5 lockstep and format v2 regression tests.
   - **Preserve:** All existing test cases green.

### New Files to Create

1. `app/src/main/java/com/example/myfoodtracker/domain/usecase/PruneStaleAnomalyOverridesUseCase.kt`
2. `app/src/test/java/com/example/myfoodtracker/domain/usecase/PruneStaleAnomalyOverridesUseCaseTest.kt`
3. `app/src/test/java/com/example/myfoodtracker/data/backup/PendingRestoreSessionCleanupTest.kt`

### Previous Story & Git Intelligence (Story 5.1 вЂ” commit `ea25923`)
- Story 5.1 established `R.style.ThemeOverlay_MyNotes_AlertDialog` (`app/src/main/res/values/themes.xml:67`) for `{rounded.lg}` (`16dp`) corner radius and `@color/surface_raised` dialog background, and the `tv_import_error` (`@color/danger`, `visibility="gone"`) inline error pattern in `fragment_settings.xml` + `SettingsFragment.kt`. Reuse both patterns verbatim for Backup & Restore!
- `SettingsViewModelTest.kt` has 15+ existing backup/restore unit tests (`backupFileName_usesIsoLocalDateAndDbSuffix`, `confirmRestore_advancesConfirmRequiredToStaged`, `restoreDialogStates_areNotClearedByObservation`, etc.). Keeping `SettingsViewModel`'s backup/restore public API intact guarantees zero regression across the entire existing test suite.
- `SharedPrefsCyclePreferencesStoreTest.kt` demonstrates how to write pure-JVM `SharedPreferences` unit tests using an in-memory fake `SharedPreferences` implementation (no Robolectric needed) вЂ” reuse that exact pattern for `PendingRestoreSessionCleanupTest.kt`.

### Anti-Patterns to Avoid
- **DO NOT** call `prefs.edit().clear()` in `PendingRestoreApplier` вЂ” that wipes `CyclePreferencesStore` and `PasscodeLockStore` in `auth_session_prefs`!
- **DO NOT** rewrite `DatabaseBackupManager` or `PendingRestoreApplier`'s SQLite WAL checkpoint, table-append, custom food serving-unit (`FORMAT_VERSION = 2`), or `RecipeIngredientLinkRemapper` logic вЂ” those are already implemented and tested.
- **DO NOT** change `BackupDatabaseUseCase.backupFileName` prefix (`myfoodtracker_backup_`) or break `SettingsViewModel.confirmRestore()`'s state transition contract (both are asserted by existing unit tests).
- **DO NOT** bump `AppDatabase` version (must remain v5) or re-add `fallbackToDestructiveMigration()`.
- **DO NOT** launch or run the Android emulator (workspace no-emulator policy; verify via `testDebugUnitTest`, `compileDebugSources`, `:app:assembleDebug`, `:app:assembleDebugAndroidTest`, and include an explicit manual on-device testing checklist in Completion Notes).

### Project Structure Notes
- Aligns with `ARCHITECTURE-SPINE.md` Structural Seed:
  - `domain/usecase/PruneStaleAnomalyOverridesUseCase.kt` (new)
  - `domain/usecase/BackupDatabaseUseCase.kt` (lockstep verified)
  - `data/backup/PendingRestoreApplier.kt` (selective prefs cleanup)
  - `data/local/SharedPrefsPasscodeAttemptTracker.kt` (`LOCKOUT_KEY_PREFIX`)
  - `MainApplication.kt` (post-restore stale anomaly pruning)
  - `di/AppModule.kt` (`PruneStaleAnomalyOverridesUseCase` factory)
  - `presentation/ui/settings/SettingsFragment.kt`, `res/layout/fragment_settings.xml`, `res/values/strings.xml`

### References
- [Source: _bmad-output/initiative-mynotes/archive-v6/epics.md#Story 5.2]
- [Source: _bmad-output/initiative-mynotes/prd-MyFoodTracker-2026-10-31/prd-MyFoodTracker-2026-10-31.md#FR-12]
- [Source: _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md#AD-6, AD-9, AD-11, AD-13]
- [Source: _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md#Settings & Data Controls, Danger Token]
- [Source: _bmad-output/initiative-mynotes/deferred-work.md#5.2-F1, Story 6.2, Story 6.3]
- [Source: _bmad-output/implementation-artifacts/5-1-historical-csv-json-data-import-with-atomic-validation-and-conflict-resolution.md]

## Dev Agent Record

### Agent Model Used

Mistral Medium 3.5 (Mistral Vibe, dev-story workflow)

### Debug Log References

- Build 1 failed: `PendingRestoreApplier.kt` вЂ” `Unresolved reference 'SharedPrefsPasscodeAttemptTracker'` (missing import after adding the companion helper). Fixed by adding the import.
- Build 2 failed: `PruneStaleAnomalyOverridesUseCaseTest` was initially written against MockK (`io.mockk.*` unresolved) вЂ” MockK is **not** a dependency of this project (suite convention is hand-rolled fakes). Rewrote the test to drive the **real** `PredictCyclesUseCase` engine over in-memory fakes (`InMemoryPeriodRepository`, `RecordingCyclePreferencesStore`) instead of subclassing (the class is not `open`). No new dependency introduced (avoids the new-dependency HALT; the story does not mandate MockK).
- Build 3: BUILD SUCCESSFUL вЂ” `testDebugUnitTest`, `compileDebugSources`, `:app:assembleDebug`, `:app:assembleDebugAndroidTest` all green (624+ tests, 0 failures).

### Completion Notes List

- **Task 1 (AD-11):** New `PruneStaleAnomalyOverridesUseCase` (pure Kotlin, `operator fun invoke()`, zero Android imports) delegates anomaly detection entirely to `PredictCyclesUseCase` and hands the anomalous cycle start dates to `CyclePreferencesStore.pruneStaleAnomalyOverrides(...)`. Registered as `factory` in `AppModule.kt`.
- **Task 2 (CRITICAL FIX):** `PendingRestoreApplier.clearRememberedSession()` no longer calls `prefs.edit().clear()` вЂ” which silently wiped `cycle_baseline_*`, `cycle_included_anomaly_dates`, and `passcode_lock_*` living in the shared `auth_session_prefs` file. The new `internal fun clearSessionAndLockoutPrefs(prefs)` (pure JVM, pinned by `PendingRestoreSessionCleanupTest`) removes only `remembered_profile_id` (via `SharedPrefsSessionStorage.clear()`) and every `lockout_*` key (prefix now exposed as `SharedPrefsPasscodeAttemptTracker.LOCKOUT_KEY_PREFIX`, reused by both key builders). `MainApplication` invokes the pruning use case post-Koin inside `if (restoredCustomFoods != null)`, in its own try/catch so a pruning error can never crash cold start. `BackupDatabaseUseCase` check-5 comment updated (no more `fallbackToDestructiveMigration()` reference); constants were already at v5/FORMAT_VERSION=2/SERVING_UNITS_TABLE and untouched.
- **Task 3 (UX-DR10):** Backup & Restore card restyled to warm MyNotes tokens (`surface_raised`/`border_hairline`/`ink_primary`/`ink_secondary`/`period_confirmed`, 1dp stroke, 16sp bold title) matching `card_cycle_settings`/`card_historical_import`; `card_backup_restore` id and inline `tv_backup_restore_error` (`@color/danger`, `gone`) added. Both `showRestoreConfirmDialog` and `showRestartDialog` now use `ThemeOverlay_MyNotes_AlertDialog` with `@color/danger`-tinted positive buttons. Inline-error rendering is driven by the retained `backupState`/`restoreState` observers (survives rotation); `showRestoreError` and all backup/restore I/O catch blocks only announce for TalkBack вЂ” no duplicate Snackbar noise; `showBackupSuccess` keeps its Snackbar. Staging order fixed: the confirm dialog's positive button now calls `stageRestore()` only, which calls `viewModel.confirmRestore()` **after** the candidate is durably staged, so `RestoreState.Staged` is never emitted before the disk sync. AC copy updated exactly (`Create Backup` / `Restore Backup` / "all current local logs" / "MyNotes must restart..." / "not a MyNotes backup"); one new string `backup_error_failed` ("Could not back up the database") backs the single clear `BackupState.Error` mapping without changing `SettingsViewModel`'s public API. `warmResumeLockGate` marks/clears the picker exemption unchanged; `dismissRestoreDialog()` retained in `onDestroyView()`.
- **Task 4:** Added 6 v5-lockstep regression tests to `BackupDatabaseUseCaseTest` (v5 expected version, all 9 required tables in order, v4 rejection, `daily_entries`/`period_logs` missing-table rejections, format v2 + serving-units constant + `SUPPORTED_FORMAT_VERSIONS == listOf(1, 2)`); new `PruneStaleAnomalyOverridesUseCaseTest` (5 tests, real engine + in-memory fakes); new `PendingRestoreSessionCleanupTest` (5 tests, in-memory `FakeSharedPreferences` reused from `data.local`, no Robolectric). Existing `SettingsViewModelTest`, `RecipeIngredientLinkRemapperTest`, `SharedPrefsCyclePreferencesStoreTest` all green (full suite: BUILD SUCCESSFUL).
- **Manual on-device testing checklist (NOT executed вЂ” workspace no-emulator policy; JVM/compile/assembly verification only):**
  1. Settings & Data в†’ Create Backup в†’ picker opens (screen stays unlocked during warm-resume lock); save; success Snackbar + TalkBack "Database backup saved as ...".
  2. Cancel the Create Document picker в†’ cache cleaned silently, no error.
  3. Restore Backup в†’ pick a valid backup в†’ danger-tinted confirm dialog with exact copy and appended file name в†’ Overwrite & Restore в†’ restart dialog в†’ Restart now в†’ app restarts, data replaced, cycle baselines and passcode lock setting **still present** (the critical regression this story fixes), custom foods + serving units restored, recipe links remapped.
  4. Cancel confirm dialog / restart dialog / picker в†’ data untouched, no staged artifacts.
  5. Pick a text file, a truncated `.db`, and a v4-schema backup в†’ inline red error in the Backup & Restore card, zero DB writes, survives rotation, TalkBack announcement.
  6. Rotate during confirm/restart dialogs в†’ dialogs re-shown from retained state.
  7. TalkBack: error announcements on restore/backup failures.

### File List

- app/src/main/java/com/example/myfoodtracker/domain/usecase/PruneStaleAnomalyOverridesUseCase.kt (new)
- app/src/main/java/com/example/myfoodtracker/di/AppModule.kt (modified)
- app/src/main/java/com/example/myfoodtracker/data/local/SharedPrefsPasscodeAttemptTracker.kt (modified)
- app/src/main/java/com/example/myfoodtracker/data/backup/PendingRestoreApplier.kt (modified)
- app/src/main/java/com/example/myfoodtracker/MainApplication.kt (modified)
- app/src/main/java/com/example/myfoodtracker/domain/usecase/BackupDatabaseUseCase.kt (modified вЂ” comment only)
- app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/SettingsFragment.kt (modified)
- app/src/main/res/layout/fragment_settings.xml (modified)
- app/src/main/res/values/strings.xml (modified)
- app/src/test/java/com/example/myfoodtracker/domain/usecase/PruneStaleAnomalyOverridesUseCaseTest.kt (new)
- app/src/test/java/com/example/myfoodtracker/data/backup/PendingRestoreSessionCleanupTest.kt (new)
- app/src/test/java/com/example/myfoodtracker/domain/usecase/BackupDatabaseUseCaseTest.kt (modified)
- _bmad-output/initiative-mynotes/archive-v6/sprint-status.yaml (status + 5.2-F1 action item)

### Change Log

- 2026-12-06: Story 5.2 implemented вЂ” selective post-restore session cleanup (critical data-wipe fix), post-restore stale anomaly override pruning (AD-11), warm MyNotes Backup & Restore card with danger-tinted dialogs and inline rotating-safe errors (UX-DR10), v5/FORMAT_VERSION=2 lockstep regression tests, and resolution of deferred item 5.2-F1 (custom food serving units in backup format вЂ” already carried by `DatabaseBackupManager`, now guarded by explicit tests).
