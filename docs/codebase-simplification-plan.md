# MyNotes Codebase Simplification & Efficiency Implementation Plan

## Goal & Architectural Guardrails

Execute the cleanup and simplification findings from the codebase efficiency audit across **5 independently buildable and verifiable phases**, cutting **~2,000+ lines of production Kotlin/XML** and **~3,500+ lines of redundant/dead tests** while speeding up Room writes, recipe logging, food search, and exports.

> [!IMPORTANT]
> **Non-Negotiable Project Constraints (`AGENTS.md`):**
> - **Zero Room schema version bump:** Keep `AppDatabase` at `version = 5`, `exportSchema = true`, and `BackupDatabaseUseCase.EXPECTED_USER_VERSION = 5` / `REQUIRED_TABLES` untouched. Unused legacy columns/tables (`users.passcode_hash`, `user_daily_goals`) remain inert in SQLite so existing databases and `.db` backups stay 100% compatible without a v5→v6 migration.
> - **Pure Kotlin `domain/`:** Keep zero `android.*` or `androidx.*` imports inside `domain/` (`BiometricManager` and `BiometricPrompt` live strictly in `presentation/ui/`).
> - **Single DI root:** Keep all Koin bindings consolidated in `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt` and keep `BundledSQLiteDriver()` on `FoodCatalogDatabase`.
> - **No emulator execution:** Verify each phase via JVM unit tests (`testDebugUnitTest`) and APK compilation (`:app:assembleDebug`, `:app:assembleDebugAndroidTest`); defer interactive `BiometricPrompt` and UI checks to manual on-device testing.

---

## Phase 1: Portrait Orientation Lock, Qualifier Cleanup & TalkBack Freeze

Stop configuration-change churn and speculative screen-reader work before touching deeper layers.

### 1.1 Lock Portrait Orientation & Delete Unused Qualifier Files
- **Modify** `app/src/main/AndroidManifest.xml`:
  - Add `android:screenOrientation="portrait"` and `tools:ignore="LockedOrientationActivity"` to `MainActivity`.
- **Delete** unused template dimension files and dead `fab_margin` resource:
  - `app/src/main/res/values-land/dimens.xml`
  - `app/src/main/res/values-w600dp/dimens.xml`
  - `app/src/main/res/values-w1240dp/dimens.xml`
  - Remove `<dimen name="fab_margin">` line from `app/src/main/res/values/dimens.xml`. *(Keep `values-sw600dp/dimens.xml`, which defines active calendar/settings margins.)*

### 1.2 Strip Explicit Rotation-Only Survival Ceremony
*(Preserve process-death recovery in `MainActivity.onSaveInstanceState(KEY_WAS_STOPPED)` and normal MVVM `ViewModel` state; remove only rotation workarounds.)*
- **Modify** `SettingsViewModel.kt` & `SettingsFragment.kt`:
  - Remove `pendingSavePayload`, `setPendingSavePayload()`, and `consumePendingSavePayload()`; hold the transient SAF `ExportPayload?` directly in `SettingsFragment` while the SAF `CreateDocument` picker is open.
  - Remove `TAG_DATE_RANGE_PICKER` post-rotation listener re-attachment in `SettingsFragment.onViewCreated` (`L176–181`) and duplicate-tag check in `showDateRangePicker()` (`L929`).
- **Modify** `DailyEntryBottomSheet.kt`:
  - Simplify `if (activity?.isChangingConfigurations != true)` guards in `onStop()` / `onDismiss()` to call `commitAndNotifyIfNeeded()` directly (relying on `DailyEntryViewModel.isDirty` to ensure single execution across `btnDone` / `onStop` / `onDismiss`).
- **Modify** `LogRecipeDialogFragment.kt`:
  - Remove `onSaveInstanceState` / `KEY_SELECTED_SLOT` rotation bundle plumbing (`L57–58, L117–122, L130`).

### 1.3 Freeze TalkBack Support & Remove Orphaned Strings
- **Keep** existing `CalendarAccessibilityFormatter` and layout `contentDescription` wiring intact (zero-regression freeze; no new TalkBack formatters or `announceForAccessibility` choreography in future features).
- **Modify** `app/src/main/res/values/strings.xml`:
  - Delete the **6 dead/orphaned** accessibility strings with zero callers: `a11y_recipe_item`, `a11y_recipe_log_row`, `a11y_settings_logout`, `a11y_logged_out`, `cd_daily_entry_period_switch`, `cd_daily_entry_note`.

---

## Phase 2: Settings-Configurable AndroidX `BiometricPrompt` & Dead/Vestigial Code Removal

Replace custom 4-digit PIN keypad + 600k PBKDF2 hashing + custom lockout tracking with OS-native `BiometricPrompt` (`BIOMETRIC_WEAK or DEVICE_CREDENTIAL`), and delete all vestigial multi-user onboarding and dead legacy classes.

### 2.1 Add AndroidX Biometric Dependency
- **Modify** `gradle/libs.versions.toml` & `app/build.gradle.kts`:
  - Add `biometric = "1.1.0"` and `androidx-biometric = { group = "androidx.biometric", name = "biometric", version.ref = "biometric" }`, wired via `implementation(libs.androidx.biometric)`.

### 2.2 Implement Settings-Configurable `BiometricPrompt` App Lock
- **Modify** `PasscodeLockStore.kt` & `SharedPrefsPasscodeLockStore.kt`:
  - Keep `isPasscodeLockEnabled(): Boolean` and `setPasscodeLockEnabled(enabled: Boolean)` backed by `"passcode_lock_enabled"` in `auth_session_prefs`.
  - Remove `getLockedProfileId()` / `setLockedProfileId()` and `KEY_LOCKED_PROFILE_ID`.
- **Rewrite** `PasscodeAuthViewModel.kt` (~35 LOC, 100% synchronous, no coroutines or `backgroundDispatcher`):
  - Constructor dependencies: `(ensureImplicitLocalProfileUseCase, passcodeLockStore, sessionRepository)`.
  - States: `Locked` and `Authenticated(profile: UserProfile)` (remove `Loading`, `NoProfiles`, and `Content` with `isAuthenticating` / `lockoutRemainingSeconds` / `passcodeError`).
  - `checkLockState()`: if `!passcodeLockStore.isPasscodeLockEnabled()`, call `val profile = ensureImplicitLocalProfileUseCase()` and emit `Authenticated(profile)`; else emit `Locked`.
  - `onUnlockSucceeded()`: call `val profile = ensureImplicitLocalProfileUseCase()`, `sessionRepository.setActiveProfile(profile)`, and emit `Authenticated(profile)`.
  - `onDeviceSecurityUnavailable()`: self-healing fallback when OS credentials were removed externally — `passcodeLockStore.setPasscodeLockEnabled(false)` then `onUnlockSucceeded()`.
- **Rewrite** `PasscodeAuthFragment.kt` (~65 LOC) & `res/layout/fragment_passcode_auth.xml` (~35 LOC):
  - Replace 11-button keypad, 4 PIN dots, `CountDownTimer`, and `ProgressBar` with a minimal centered lock screen: title, subtitle, and a single **"Unlock"** `MaterialButton` (`btn_unlock`). Keep the `OnBackPressedCallback` calling `requireActivity().moveTaskToBack(true)`.
  - When `PasscodeAuthState.Locked` is observed (and in `btn_unlock.setOnClickListener`):
    1. Check `BiometricManager.from(requireContext()).canAuthenticate(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)`.
    2. If `!= BiometricManager.BIOMETRIC_SUCCESS`, call `viewModel.onDeviceSecurityUnavailable()` (prevents permanent lockout if user removed their OS screen lock).
    3. Otherwise launch `BiometricPrompt(this, ContextCompat.getMainExecutor(requireContext()), callback)` with `PromptInfo.Builder().setTitle(...).setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL).build()` *(do not set negative button text — forbidden when `DEVICE_CREDENTIAL` is enabled)*. Guard with a local `isPromptShowing` boolean so `onResume()` does not stack duplicate OS prompts.
    4. `onAuthenticationSucceeded` → `viewModel.onUnlockSucceeded()` → navigate `R.id.action_passcodeAuthFragment_to_calendarFragment`.
- **Refactor Settings Toggle** in `SettingsFragment.kt` & `SettingsViewModel.kt`:
  - In `SettingsViewModel`: delete `enablePasscodeLock(...)`, `disablePasscodeLock(...)`, `clearPasscodeToggleState()`, `PasscodeToggleState`, `enablePasscodeLockUseCase`, `disablePasscodeLockUseCase`, and `backgroundDispatcher`. Add synchronous `fun setAppLockEnabled(enabled: Boolean)` which calls `passcodeLockStore.setPasscodeLockEnabled(enabled)` and `refreshProfile()`.
  - In `SettingsFragment`: delete `pinDialog`, `pinDialogBinding`, `showEnablePasscodeDialog()`, `showDisablePasscodeDialog()`, `dismissPinDialog()`, `setPinDialogInteractive()`, `showPinDialogError()`, and `mapPasscodeErrorMessage()`.
  - Wire `binding.switchPasscodeLock.setOnCheckedChangeListener`:
    - Always revert visual switch position first via `suppressSwitchListener` until confirmed.
    - **`OFF → ON` (enabling App Lock):**
      Check `BiometricManager.from(requireContext()).canAuthenticate(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)`.
      - If `== BIOMETRIC_SUCCESS`: call `viewModel.setAppLockEnabled(true)` immediately and show `R.string.settings_passcode_enabled` Snackbar.
      - Else: keep switch `OFF` and show a Snackbar instructing the user to set up a screen lock / biometric in Android Settings first.
    - **`ON → OFF` (disabling App Lock — confirmed by immediate `BiometricPrompt`):**
      Check `canAuthenticate(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)`.
      - If `== BIOMETRIC_SUCCESS`: call `warmResumeLockGate.onExternalPickerLaunched()` (so OEM biometric activities that stop/start `MainActivity` don't bounce to `PasscodeAuthFragment` mid-confirmation) and **immediately launch `BiometricPrompt`**. On `onAuthenticationSucceeded`, call `viewModel.setAppLockEnabled(false)` and show `R.string.settings_passcode_disabled` Snackbar. On cancel/error/dismiss, leave switch `ON` and clear `warmResumeLockGate`.
      - Else (OS lock was unenrolled externally): call `viewModel.setAppLockEnabled(false)`.

### 2.3 Delete Custom PIN / PBKDF2 / Lockout & Vestigial `ProfileSetup` + Dead Legacy Files
- **Delete 16 production Kotlin files:**
  1. `domain/security/PasscodeHasher.kt`
  2. `domain/security/LockoutPolicy.kt`
  3. `domain/security/PasscodeLockoutException.kt`
  4. `domain/repository/PasscodeAttemptStore.kt`
  5. `data/local/SharedPrefsPasscodeAttemptTracker.kt`
  6. `domain/usecase/AuthenticateUserUseCase.kt`
  7. `domain/usecase/EnablePasscodeLockUseCase.kt`
  8. `domain/usecase/DisablePasscodeLockUseCase.kt`
  9. `domain/usecase/CreateProfileUseCase.kt`
  10. `domain/usecase/RestoreRememberedSessionUseCase.kt`
  11. `presentation/ui/auth/ProfileSetupFragment.kt`
  12. `presentation/viewmodel/ProfileSetupViewModel.kt`
  13. `presentation/MealViewModel.kt`
  14. `domain/usecase/AddMealEntryUseCase.kt`
  15. `domain/usecase/UpdateMealEntryUseCase.kt`
  16. `domain/usecase/GetMealEntriesUseCase.kt`
- **Delete 7 XML layout & drawable files (+ unused PIN/onboarding strings in `strings.xml`):**
  - `res/layout/dialog_passcode_pin.xml`
  - `res/layout/fragment_profile_setup.xml`
  - `res/drawable/bg_keypad_button.xml`, `bg_pin_dot_empty.xml`, `bg_pin_dot_error.xml`, `bg_pin_dot_filled.xml`, `ic_backspace.xml`
- **Clean up references & dead repository/DAO/VM methods:**
  - `res/navigation/nav_graph.xml`: remove `profileSetupFragment` and `action_passcodeAuthFragment_to_profileSetupFragment`.
  - `MainActivity.kt`: remove `currentDestId != R.id.profileSetupFragment`.
  - `PendingRestoreApplier.kt`: remove `SharedPrefsPasscodeAttemptTracker.LOCKOUT_KEY_PREFIX` sweep (keep `SharedPrefsSessionStorage(prefs).clear()` or collapse `SessionStorage` into `SessionRepositoryImpl`).
  - `UserRepository` / `UserRepositoryImpl` / `UserProfileDao`: remove `verifyPasscode`, `updatePasscodeHash`, `hasPasscodeHash`, `hasProfiles`, `isUsernameTaken`, `getProfileById` (keep `UserProfileEntity.passcodeHash` column defaulted to `""` so Room v5 schema is untouched).
  - `SessionRepository` / `SessionRepositoryImpl`: remove dead `isLoggedIn()` and `forgetRememberedProfile()`.
  - Remove dead methods across repositories/DAOs/models: `MealRepository.addMealEntry` & `updateMealEntry`, `MealDao.updateMealTitle` & `getAllMealsWithFoods`, `DailyEntryRepository.upsertEntry` & `deleteEntryByDate`, `PeriodRepository.upsertLog` & `deleteLogByDate`, `PeriodLogDao.upsert`/`updateByDate`/`deleteByDate`, `RecipeRepository.deleteIngredient`, `RecipeDao.deleteIngredient`/`getRecipesByProfileId`/`getIngredientsByRecipeId`/`updateRecipeName`, `WaterRepository.getWaterLogs`, `WaterLogDao.getWaterLogsByProfileIdAndDate`, `FoodCatalogDao.countFoods`/`deleteFoodById`, and the 5 unused alias getters in `DailyGoal.kt`.
  - Remove dead fields/methods in active ViewModels: `saveRecipe`/`saveError`/`clearSaveError`/`clearLogError` in `RecipeViewModel.kt`, `pendingDeletedIndex` in `DashboardViewModel.kt`, `error` LiveData in `FoodSearchViewModel.kt`, and `selectedDate` in `CalendarViewModel.kt`.
  - Update `di/AppModule.kt` bindings and update `androidTest/.../MainActivityBottomNavTest.kt` to drop `PasscodeHasher` / `setLockedProfileId` / `profileSetupFragment` references so `:app:assembleDebugAndroidTest` compiles cleanly.

---

## Phase 3: Remove Redundant UI Guards & Layered Input Re-Validation

Eliminate useless click/lifecycle guards and 2x–4x validation checks already prevented by XML controls.

### 3.1 Strip Useless Click/Dialog & Synchronous `isAdded` Guards
- `SettingsFragment.kt:554`: remove `positiveButton.isEnabled = false` right before synchronous `stageRestore()` / `dismissRestoreDialog()`.
- `CalendarFragment.kt:86–91`: replace `!childFragmentManager.isStateSaved && findFragmentByTag(...) == null` + `showNow(...)` with `.show(childFragmentManager, DailyEntryBottomSheet.TAG)`.
- Remove the ~32 redundant `if (!isAdded)` / `_binding == null` guards inside synchronous click listeners and `viewLifecycleOwner` observers across `DashboardFragment` (keep only `L388, L401` inside `withEndAction` animator callbacks), `SettingsFragment` (remove nested duplicate checks inside `showBackupRestoreError`/`hideBackupRestoreError`/`showSuccess`/`showMessage`), `RecipeBuilderFragment`, and `RecipeListFragment`.

### 3.2 Strip UI-Constrained & Multi-Layer Input Re-Validation
- **Meal slots (`inputType="none"` fixed 4-option dropdowns):**
  - Remove `if (slot !in slots)` checks in `DashboardFragment:490–495`, `LogFoodQuantityDialogFragment:81–88` (unified dialog in Phase 4), and `LogRecipeDialogFragment:69–75`.
  - Remove `try { ... } catch (_: IllegalArgumentException) { return }` wrappers in `DashboardViewModel.kt:111–130`.
  - Remove duplicate 2nd-layer `require(slot in setOf(...))` and `.trim()` in `MealRepositoryImpl.kt:66–67, 106–107`.
- **Unsigned numeric & length-capped controls:**
  - Remove unreachable `< 0` and `.isFinite()` branches on `inputType="number"` / `"numberDecimal"` inputs in `DashboardFragment:521` and `CreateCustomFoodDialogFragment:99, 139` *(keep empty/`"."`/`"0"` and upper-bound checks)*, and remove `.trim()` on `inputType="number"` baseline inputs in `SettingsViewModel:137, 165`.
  - Remove UI-enforced `length <= 100` and `unit in listOf("g", "ml", "servings")` checks in `CreateCustomFoodUseCase.kt:22–26` (and ensure `CreateCustomFoodDialogFragment` surfaces upper-bound `100_000`/`10_000` errors cleanly).
- **Date pickers, cycle bounds, calendar bounds, chips & DB-persisted recipes:**
  - Remove `if (range.from.isAfter(range.to))` and dead `catch (IllegalArgumentException)` in `SettingsViewModel.kt:436–446` (`MaterialDatePicker.dateRangePicker()` guarantees `from <= to`).
  - Remove 4th-layer `.coerceIn(...)` in `PredictCyclesUseCase.kt:56–59` (already enforced by `SettingsViewModel` and `SharedPrefsCyclePreferencesStore`) and deduplicate `.filter { it.isConfirmed }` between `GetCalendarMonthUseCase:26` and `PredictCyclesUseCase`.
  - Remove `clampYearMonth()`, unreachable `if (baseDays.isEmpty())` in `CalendarViewModel.kt:110–136`, and `gridStartDate.isAfter(gridEndDate)` in `GetCalendarMonthUseCase:24`.
  - Consolidate 3x chip lowercase/trim normalization so it runs in one place (`SaveDailyRecordUseCase` + `HistoricalImportParser`), simplifying `DailyEntryViewModel` (`toggleMood`/`toggleSleepQuality`/`toggleEnergyLevel` + `toSnapshot()`).
  - Remove DB-persisted ingredient macro re-validation (`L34–46, L65`) in `LogRecipeUseCase.kt` (`SaveRecipeUseCase` is the sole writer and already validates on save), remove redundant `saveError` plumbing in `RecipeBuilderFragment.kt:69–83`, and drop redundant internal `require(...)` checks in `DailyEntryDao.saveDailyRecord` (`L80–85`) and `PreviewHistoricalImportUseCase` (`L42–44`).

---

## Phase 4: Database Query Optimization & Code Deduplication

Eliminate discarded full-table/full-day queries and merge copy-pasted dialogs, models, and helpers.

### 4.1 Eliminate Discarded Write-Then-Requery Churn & Whole-Table Kotlin Scans
1. **Stop returning discarded query lists from `MealRepository` writes:**
   - Change `MealRepository.deleteMealEntry`, `logQuickAdd`, `logFoodEntry`, and `restoreMealEntry` (and `DeleteMealEntryUseCase`, `LogQuickAddUseCase`, `LogFoodEntryUseCase`, `RestoreMealEntryUseCase`) to return `Unit` instead of running `getMealEntries()` / `getMealEntriesByDate(date)` after every write.
   - Add `MealRepository.logFoodEntries(entries: List<...>, mealSlot: String, date: String)` backed by a single `@Transaction` in `MealDao` so `LogRecipeUseCase.kt` inserts all N recipe ingredients in **1 atomic transaction and 0 SELECT queries** (down from N transactions + N discarded `@Relation` SELECTs).
   - Hoist `DateTimeFormatter.ofPattern("HH:mm")` to a `companion object` constant in `MealRepositoryImpl`.
2. **Replace 3 whole-table Kotlin scans with targeted SQL queries:**
   - **Recipe lookup by ID:** Add `@Transaction @Query("SELECT * FROM recipes WHERE id = :id AND profile_id = :profileId LIMIT 1")` to `RecipeDao.kt` and use it in `RecipeRepositoryImpl.getRecipeById` instead of loading all recipes into memory.
   - **Custom food frequency boost:** Add `@Query("SELECT LOWER(TRIM(f.name)) AS foodName, COUNT(*) AS count FROM foods f INNER JOIN meals m ON f.meal_id = m.id WHERE m.profile_id = :profileId AND TRIM(f.name) != '' GROUP BY LOWER(TRIM(f.name))")` to `MealDao.kt`, exposed via `MealRepository.getLoggedFoodFrequencies(): Map<String, Int>`, and use it in `SearchFoodUseCase.kt` instead of loading every `MealWithFoods` row in the database on every search keystroke.
   - **Date-bounded log export:** Add `@Transaction @Query("SELECT * FROM meals WHERE profile_id = :profileId AND date BETWEEN :fromDate AND :toDate")` to `MealDao` and `@Query("SELECT * FROM water_logs WHERE profile_id = :profileId AND logged_date BETWEEN :fromDate AND :toDate")` to `WaterLogDao.kt`, exposed on `MealRepository` / `WaterRepository`, and use them in `ExportLogsUseCase.kt`.

### 4.2 Consolidate Duplicated UI Dialogs, Domain Models & Helpers
- **Unify Food Quantity Dialogs (~130 Kotlin LOC + 82 XML LOC saved):**
  - Merge `LogFoodQuantityDialogFragment.kt` and `RecipeIngredientQuantityDialogFragment.kt` into one parameterized dialog (`showMealSlot: Boolean` + configurable `requestKey`), keeping `dialog_log_food_quantity.xml` (toggling `til_log_food_slot.isVisible = showMealSlot`) and **deleting** `RecipeIngredientQuantityDialogFragment.kt` and `res/layout/dialog_recipe_ingredient_quantity.xml`.
- **Deduplicate shared UI & domain utilities:**
  - Extract shared `capIngredientScrollHeight()` extension used by `LogRecipeDialogFragment` and `RecipeDetailDialogFragment`.
  - Reuse `RecipeDetailFormatter.formatQuantity()` in `RecipeIngredientAdapter` and `DashboardFragment`, and reuse `DailyEntryDateFormatter.formatHeaderDate()` in `DashboardViewModel`.
  - Merge `NewRecipeIngredient` into `RecipeIngredient(val id: Long = 0, ...)` in `Recipe.kt`.
  - Extract shared SQLite/file helpers (`isIntegrityOk`, `deleteSidecars`, `stagingDirectory`) used by both `DatabaseBackupManager` and `PendingRestoreApplier`.
  - Deduplicate `SettingsViewModel` baseline cycle/period update logic into one private helper.

---

## Phase 5: Test Suite Pruning & Consolidation

Trim **~3,500+ lines** of dead, fake-testing, mock-echo, and 3x–4x duplicated tests while preserving full coverage of business logic, migrations, FTS5, backup/restore, cycle prediction, and historical import.

### 5.1 Delete 22 Low-Value / Obsolete Test Files
*(Before deleting `CreateProfileUseCaseTest.kt`, move `FakeUserRepository` into a shared `app/src/test/java/com/example/myfoodtracker/testutil/FakeUserRepository.kt` if still needed by any retained test, or inline the minimal stub into `PasscodeAuthViewModelTest.kt`.)*

1. **Deleted feature & dead-code suites (8 files — removed alongside Phase 2):**
   - `domain/security/PasscodeHasherTest.kt` (132)
   - `domain/security/LockoutPolicyTest.kt` (76)
   - `data/local/SharedPrefsPasscodeAttemptTrackerTest.kt` (183)
   - `domain/usecase/AuthenticateUserUseCaseTest.kt` (342)
   - `domain/usecase/PasscodeLockUseCasesTest.kt` (178)
   - `domain/usecase/CreateProfileUseCaseTest.kt` (167)
   - `presentation/viewmodel/ProfileSetupViewModelTest.kt` (162)
   - `domain/usecase/RestoreRememberedSessionUseCaseTest.kt` (52)
2. **IDE templates (2 files):**
   - `test/.../ExampleUnitTest.kt` (17)
   - `androidTest/.../ExampleInstrumentedTest.kt` (24)
3. **1-line pass-through UseCase suites that only test their own `Fake*Repository` maps (7 files):**
   - `domain/usecase/GetMealEntriesByDateUseCaseTest.kt` (78)
   - `domain/usecase/GetWaterTotalUseCaseTest.kt` (71)
   - `domain/usecase/LogWaterUseCaseTest.kt` (77)
   - `domain/usecase/RestoreMealEntryUseCaseTest.kt` (115)
   - `domain/usecase/RecipeQueryUseCasesTest.kt` (93)
   - `domain/usecase/GetDailyRecordUseCaseTest.kt` (83)
   - `domain/usecase/HasCalendarHistoryUseCaseTest.kt` (65)
4. **Trivial wrapper, constant, duplicate & `NoOpSQLiteStatement` mock suites (5 files):**
   - `data/local/SharedPrefsPasscodeLockStoreTest.kt` (32)
   - `presentation/navigation/BottomNavVisibilityTest.kt` (52 — covered by `MainActivityBottomNavTest` in `androidTest`)
   - `presentation/ui/calendar/CalendarPagerAdapterTest.kt` (27)
   - `presentation/ui/calendar/DailyEntryDateFormatterTest.kt` (27)
   - `data/db/AppDatabaseMigration4To5Test.kt` (90 — covered against real SQLite by `androidTest/AppDatabaseMigrationTest.kt`)

### 5.2 Trim Broken, Mock-Echo & Duplicate Tests in Retained Suites
- **Rewrite** `PasscodeAuthViewModelTest.kt` (~50 LOC covering `checkLockState` ON/OFF, `onUnlockSucceeded`, and `onDeviceSecurityUnavailable`).
- **Trim** `UserRepositoryImplTest.kt`: remove PBKDF2 hash-upgrade tests and the broken `updatePasscodeHash_updatesStoredHash` test (`L141–148`, which called `fakeDao` directly without invoking `repository`).
- **Trim** `FoodCatalogAssetTest.kt`: remove `seedScript_hermeticSelfTestPasses` (`L43–63`, which spawns Python and swallows all exceptions).
- **Trim** `SettingsViewModelTest.kt`: remove the fake `setDateRange_survivesRecreation` duplicate (`L245–254`), `pendingSavePayload_*` rotation tests (`L559–592`), obsolete PIN/lockout toggle tests (`L166–209` — replace with 1 concise test for `setAppLockEnabled(true/false)`), and the 12 one-line backup/restore `MutableLiveData` setter-echo tests (`L391–530`).
- **Trim** `RecipeBuilderViewModelTest.kt` and `RecipeViewModelTest.kt`: remove trivial `MutableLiveData` getter/setter echoes, deleted `RecipeViewModel.saveRecipe` tests, and UI-impossible blank/invalid date tests.
- **Deduplicate** within-file 2x–3x repeats in `MealRepositoryImplTest.kt` (~92 LOC), `FoodCatalogRepositoryImplTest.kt` (~112 LOC of `FtsQueryBuilder` re-tests), `ExportLogsUseCaseTest.kt` (~120 LOC), `SearchFoodUseCaseTest.kt` (~64 LOC), `BackupDatabaseUseCaseTest.kt` (~74 LOC incl. literal constant assertions), and UI-constrained validation tests removed in Phase 3 (`CreateCustomFoodUseCaseTest`, `LogFoodEntryUseCaseTest`, `LogQuickAddUseCaseTest`, `LogRecipeUseCaseTest`, `SaveRecipeUseCaseTest`, `DashboardViewModelTest`, `FoodSearchViewModelTest`).

---

## Verification & Manual On-Device Testing Checklist

### Automated Verification (Run at the End of Every Phase)
1. Verify Java 21 / Android SDK environment per `AGENTS.md`.
2. Run JVM unit test suite: `./gradlew testDebugUnitTest` (or `.\gradlew.bat testDebugUnitTest` on Windows).
3. Run debug & instrumented test assembly: `./gradlew :app:assembleDebug :app:assembleDebugAndroidTest`.

### Explicit Manual On-Device Testing Notice (Required per `AGENTS.md` — Do NOT Launch Emulator)
Because running the Android emulator is disabled by project policy, the following flows **must be verified manually on a physical Android 15+ (API 35+) device** after implementation:
1. **Portrait lock:** Rotate the physical device on Calendar, Daily Entry sheet, Nutrition Dashboard, Recipe Builder, and Settings — verify orientation stays locked to portrait with zero flicker or state loss.
2. **App Lock `OFF` (default):** Cold-launch the app — verify it lands directly on Calendar / Notes with no prompt or flash.
3. **Settings `OFF → ON`:**
   - With device biometric/screen lock enrolled: toggle App Lock `ON` in Settings → verify it flips `ON` immediately without an extra prompt and reveals the "Lock app" button.
   - *(Optional)* On a device with screen lock set to "None": toggle App Lock `ON` → verify switch stays `OFF` and shows the setup Snackbar.
4. **Settings `ON → OFF` (immediate `BiometricPrompt` confirmation):**
   - Toggle App Lock `OFF` → verify Android's native `BiometricPrompt` sheet appears immediately (`BIOMETRIC_WEAK` or device PIN/pattern/password fallback).
   - Cancel/dismiss the prompt → verify App Lock switch remains `ON` and app does not navigate away from Settings.
   - Complete biometric/device credential on the prompt → verify App Lock switch flips `OFF`.
5. **Cold-start & background-resume unlock:** With App Lock `ON`, background the app (Home button) and reopen (and test cold start + "Lock app" button) → verify `BiometricPrompt` auto-launches, Back button minimizes the app without revealing screens, dismissing + tapping **"Unlock"** re-opens `BiometricPrompt`, and authenticating enters Calendar cleanly.
6. **Instrumented test suite on physical device:** Run `./gradlew connectedDebugAndroidTest` against a physical USB-connected device to execute `MainActivityBottomNavTest`, `AppDatabaseMigrationTest`, `DailyEntryDaoTest`, `FoodCatalogFtsTest`, `RecipeDaoTest`, and `CatalogCustomFoodPreserverTest`.
