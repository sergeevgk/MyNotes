---
title: 'Replace Custom PIN/PBKDF2 with BiometricPrompt & Remove Vestigial Code'
type: refactor
ticket: 2
created: '2026-12-09'
status: built
baseline_revision: '3371d76ed8cdd9be1b7055fdfc92f4b46d8e9836'
route: full
route_source: auto
risk: high
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - docs/codebase-simplification-plan.md
  - _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
  - _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md
  - _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E06-REQ-03, E06-REQ-04, E06-REQ-05, E06-REQ-06, INV-1, INV-2, INV-3, INV-4

**Problem:** MyNotes maintains a custom 4-digit PIN keypad, 600k-iteration PBKDF2 hashing, custom lockout tracking, vestigial multi-user `ProfileSetup` flows, and dead repository/DAO/ViewModel methods that add complexity and maintenance burden without improving security over OS credentials.

**Approach:** Replace custom PIN/PBKDF2/lockout with Settings-configurable AndroidX `BiometricPrompt` (`BIOMETRIC_WEAK | DEVICE_CREDENTIAL`) strictly in `presentation/ui/`, delete the 16 obsolete Kotlin files and 7 XML/drawable files plus dead DAO/repository/ViewModel methods, and update affected unit and instrumented tests so the app builds and passes JVM tests cleanly with zero Room schema bump.

## Boundaries & Constraints

**Always:**
- `INV-1`: Keep `AppDatabase` at `version = 5`, `exportSchema = true`, `BackupDatabaseUseCase` lockstep constants unchanged, and `UserProfileEntity.passcodeHash` column present with default `""`.
- `INV-2`: Keep `domain/` pure Kotlin with zero `android.*` or `androidx.*` imports (`BiometricManager` and `BiometricPrompt` live strictly in `presentation/ui/`).
- `INV-3`: Keep `AppModule.kt` as the sole Koin DI root and preserve `BundledSQLiteDriver()` on `FoodCatalogDatabase`.
- `INV-4`: Verify via `testDebugUnitTest`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest`; never launch an Android emulator.
- Preserve `WarmResumeLockGate` SAF/external-picker exemption, `PasscodeAuthFragment` Back-to-minimize behavior, portrait-only lock, and TalkBack freeze (no new TalkBack formatters or `announceForAccessibility` calls).

**Never:**
- Never add custom PIN keypads, PBKDF2/KDF hashing, or custom lockout trackers.
- Never set negative button text on `BiometricPrompt.PromptInfo` when `DEVICE_CREDENTIAL` is enabled (throws `IllegalArgumentException`).
- Never reach into later epic tickets: `6.3` (redundant UI guards & layered input re-validation), `6.4` (Room query optimization & shared dialog/helper consolidation), or `6.5` (non-Phase-2 test pruning & retained test deduplication).

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| E06-REQ-03 | App Lock OFF on launch | `isPasscodeLockEnabled == false` | `checkLockState()` ensures implicit profile and emits `Authenticated`; navigates to `calendarFragment` | No error expected |
| E06-REQ-03 | App Lock ON unlock | `isPasscodeLockEnabled == true`, OS lock enrolled | `PasscodeAuthFragment` shows centered Unlock screen and launches `BiometricPrompt`; success sets active profile and navigates to `calendarFragment`; Back minimizes task | Prompt cancel/error keeps Unlock screen visible for retry; `isPromptShowing` prevents duplicate prompts |
| E06-REQ-04 | OS screen lock removed | `isPasscodeLockEnabled == true`, `canAuthenticate != BIOMETRIC_SUCCESS` | `onDeviceSecurityUnavailable()` disables App Lock in store, sets active profile, emits `Authenticated` | Prevents permanent lockout |
| E06-REQ-05 | Settings `OFF -> ON` | Toggle ON with/without OS lock | Enrolled (`BIOMETRIC_SUCCESS`): enables immediately + Snackbar; not enrolled: switch stays OFF + setup Snackbar | Switch visually reverted before confirmation |
| E06-REQ-05 | Settings `ON -> OFF` | Toggle OFF with/without OS lock | Enrolled: marks `warmResumeLockGate`, launches `BiometricPrompt`, disables on success + Snackbar; not enrolled: disables immediately | Cancel/error leaves switch ON and clears `warmResumeLockGate` |
| E06-REQ-06 | Vestigial code removal | 16 Kotlin + 7 XML/drawable files & dead methods deleted | Zero unresolved references across `main`, `test`, `androidTest` | Compile & JVM tests fail fast if any caller remains |
| INV-1 | Schema compatibility | `AppDatabase` v5 + `UserProfileEntity` | `passcode_hash` column retained with default `""`; no migration needed | Room schema export & backup check stay valid |

</frozen-after-approval>

## Code Map

- `gradle/libs.versions.toml` (L1–41), `app/build.gradle.kts` (L47–73) -- Add `biometric = "1.1.0"` and `implementation(libs.androidx.biometric)` (`minSdk = 35`).
- `app/src/main/java/com/example/myfoodtracker/domain/repository/PasscodeLockStore.kt`, `data/local/SharedPrefsPasscodeLockStore.kt` -- Keep `isPasscodeLockEnabled`/`setPasscodeLockEnabled` (`"passcode_lock_enabled"`); remove `getLockedProfileId`/`setLockedProfileId`/`KEY_LOCKED_PROFILE_ID`.
- `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/PasscodeAuthViewModel.kt` -- Rewrite synchronous (~35 LOC) with `(ensureImplicitLocalProfileUseCase, passcodeLockStore, sessionRepository)`, states `Locked` & `Authenticated(profile)`, methods `checkLockState()`, `onUnlockSucceeded()`, `onDeviceSecurityUnavailable()`.
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/auth/PasscodeAuthFragment.kt`, `app/src/main/res/layout/fragment_passcode_auth.xml` -- Minimal centered lock screen (`btn_unlock` reusing `@string/action_unlock`), `BiometricPrompt` (`BIOMETRIC_WEAK or DEVICE_CREDENTIAL`), `isPromptShowing` guard, keep Back-to-minimize and `action_passcodeAuthFragment_to_calendarFragment`.
- `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/SettingsViewModel.kt`, `presentation/ui/settings/model/SettingsUiState.kt`, `presentation/ui/settings/SettingsFragment.kt` -- Remove `PasscodeToggleState`, `enablePasscodeLock`/`disablePasscodeLock`/`clearPasscodeToggleState`, `backgroundDispatcher`, and all `pinDialog` helpers; add synchronous `setAppLockEnabled(enabled: Boolean)`; wire `switchPasscodeLock` with `BiometricManager`/`BiometricPrompt` and `warmResumeLockGate.markExternalPickerLaunched()` / `clearExternalPickerExemption()`.
- `app/src/main/res/values/strings.xml` -- Update App Lock summary/title copy, add BiometricPrompt & no-screen-lock Snackbar strings, delete dead PIN/lockout/profile-setup strings.
- `app/src/main/res/navigation/nav_graph.xml`, `MainActivity.kt` (L139), `data/backup/PendingRestoreApplier.kt` (L14, L425–433), `di/AppModule.kt` -- Remove `profileSetupFragment` route/check, remove `LOCKOUT_KEY_PREFIX` sweep, update DI bindings (preserve `BundledSQLiteDriver()`).
- `app/src/main/java/com/example/myfoodtracker/data/db/entity/UserProfileEntity.kt` (L18) -- Add default `= ""` to `passcodeHash` without altering column definition.
- Repositories/DAOs/Models/ViewModels with dead members -- `UserRepository`/`UserRepositoryImpl`/`UserProfileDao`, `SessionRepository`/`SessionRepositoryImpl`, `MealRepository`/`MealRepositoryImpl`/`MealDao`, `DailyEntryRepository`/`DailyEntryRepositoryImpl`, `PeriodRepository`/`PeriodRepositoryImpl`/`PeriodLogDao`, `RecipeRepository`/`RecipeRepositoryImpl`/`RecipeDao`, `WaterRepository`/`WaterRepositoryImpl`/`WaterLogDao`, `FoodCatalogDao`, `DailyGoal.kt`, `RecipeViewModel.kt`, `DashboardViewModel.kt`, `FoodSearchViewModel.kt`, `CalendarViewModel.kt` + `CalendarFragment.kt` (L85 `selectDay`).
- Tests to extract fakes / delete / update -- Extract `FakeSharedPreferences` (from `SharedPrefsPasscodeAttemptTrackerTest.kt`), `FakeAuthUserRepository`/`FakeSessionRepository` (from `AuthenticateUserUseCaseTest.kt`), and `FakePasscodeLockStore` (from `PasscodeLockUseCasesTest.kt`); delete 7 obsolete auth/profile-setup test files; rewrite `PasscodeAuthViewModelTest`; trim `PasscodeLockUseCasesTest`, `SettingsViewModelTest`, `UserRepositoryImplTest`, `PendingRestoreSessionCleanupTest`, and dead fake overrides; update `androidTest` (`MainActivityBottomNavTest`, `AppDatabaseMigrationTest`, `RecipeDaoTest`, `FoodCatalogFtsTest`).

## Tasks & Acceptance

**Execution:**
- [x] `gradle/libs.versions.toml`, `app/build.gradle.kts` -- Add `androidx.biometric:biometric:1.1.0` dependency -- Required for `BiometricManager` and `BiometricPrompt`.
- [x] `PasscodeLockStore.kt`, `SharedPrefsPasscodeLockStore.kt`, `PasscodeAuthViewModel.kt`, `PasscodeAuthFragment.kt`, `res/layout/fragment_passcode_auth.xml`, `res/values/strings.xml` -- Remove locked-profile ID methods, rewrite `PasscodeAuthViewModel` and `PasscodeAuthFragment` for `BiometricPrompt` + self-healing fallback, update lock screen layout and strings -- Implements E06-REQ-03 and E06-REQ-04.
- [x] `SettingsUiState.kt`, `SettingsViewModel.kt`, `SettingsFragment.kt` -- Replace PIN dialog & async toggle use cases with synchronous `setAppLockEnabled(enabled)` and `BiometricManager`/`BiometricPrompt` confirmation guarded by `warmResumeLockGate` -- Implements E06-REQ-05.
- [x] 16 obsolete Kotlin files & 7 XML/drawable files (per `docs/codebase-simplification-plan.md` §2.3), `res/navigation/nav_graph.xml`, `MainActivity.kt`, `PendingRestoreApplier.kt`, `di/AppModule.kt` -- Delete vestigial PIN/PBKDF2/lockout/ProfileSetup/legacy meal files and clean up navigation, restore cleanup, and Koin bindings -- Implements E06-REQ-06 and INV-3.
- [x] `UserProfileEntity.kt`, `UserRepository*`/`UserProfileDao`, `SessionRepository*`, `MealRepository*`/`MealDao`, `DailyEntryRepository*`, `PeriodRepository*`/`PeriodLogDao`, `RecipeRepository*`/`RecipeDao`, `WaterRepository*`/`WaterLogDao`, `FoodCatalogDao`, `DailyGoal.kt`, `RecipeViewModel.kt`, `DashboardViewModel.kt`, `FoodSearchViewModel.kt`, `CalendarViewModel.kt`, `CalendarFragment.kt` -- Add `passcodeHash = ""` default and delete dead methods/fields listed in §2.3 -- Completes E06-REQ-06 while preserving INV-1 and INV-2.
- [x] `app/src/test/...` & `app/src/androidTest/...` -- Extract shared fakes (`FakeSharedPreferences`, `FakeAuthUserRepository`, `FakeSessionRepository`, `FakePasscodeLockStore`), delete the 7 obsolete deleted-feature test suites, rewrite `PasscodeAuthViewModelTest` covering E06-REQ-03/04, update `SettingsViewModelTest` (`setAppLockEnabled`) and affected unit/instrumented tests (`MainActivityBottomNavTest`, `AppDatabaseMigrationTest`, `RecipeDaoTest`, `FoodCatalogFtsTest`) -- Proves behavior and keeps `testDebugUnitTest` and `assembleDebugAndroidTest` green.

**Acceptance Criteria:**
- E06-REQ-03: WHEN App Lock is enabled and OS credentials are available, `PasscodeAuthFragment` shall display the centered Unlock screen, launch `BiometricPrompt` (`BIOMETRIC_WEAK | DEVICE_CREDENTIAL`), navigate to `calendarFragment` on success, and minimize the task on Back.
- E06-REQ-04: IF `BiometricManager.canAuthenticate` does not return `BIOMETRIC_SUCCESS` on unlock, THEN `PasscodeAuthViewModel.onDeviceSecurityUnavailable()` shall persist App Lock disabled, set the active profile, and emit `Authenticated`.
- E06-REQ-05: WHEN toggling App Lock `OFF -> ON` in `SettingsFragment`, the system shall require `BIOMETRIC_SUCCESS` (enabling immediately or showing a setup Snackbar); WHEN toggling `ON -> OFF`, the system shall confirm via immediate `BiometricPrompt` (with `warmResumeLockGate` exemption) unless OS credentials were unenrolled.
- E06-REQ-06: The 16 obsolete Kotlin files, 7 XML/drawable files, `profileSetupFragment` route, and dead repository/DAO/ViewModel methods shall be deleted with zero unresolved references across `main`, `test`, and `androidTest`.
- INV-1/INV-2/INV-3/INV-4: `AppDatabase` stays at `version = 5` with `passcode_hash` intact, `domain/` has zero `android.*`/`androidx.*` imports, `AppModule.kt` retains `BundledSQLiteDriver()`, and verification runs without launching an emulator.

## Implementation Notes

- Implemented AndroidX `BiometricPrompt` (`BIOMETRIC_WEAK | DEVICE_CREDENTIAL`) App Lock and Settings toggle, deleted 16 obsolete Kotlin files and 7 XML/drawable files, removed dead repository/DAO/model/ViewModel methods while preserving Room v5 (`UserProfileEntity.passcodeHash = ""`), extracted shared test fakes, and updated JVM and instrumented test suites.
- Patched all 4 `quick` review findings (`hasAutoPrompted` cancel-loop guard in `PasscodeAuthFragment`, `rememberDevice = true` in `PasscodeAuthViewModel.onUnlockSucceeded()`, `BundledSQLiteDriver` query in `FoodCatalogFtsTest`, and enrollment-aware check in `MainActivityBottomNavTest`).

## Plan Change Log

## Review Triage Log

- **Pass 1 (`quick`):** 1 high, 3 medium, 0 low, 0 false, 0 maybe-false.
  - `PasscodeAuthFragment.kt:52-67,87-89` — `onAuthenticationError` resets `isPromptShowing = false`, and when the activity resumes after a `BiometricPrompt`/`DEVICE_CREDENTIAL` cancel, `onResume()` calls `viewModel.checkLockState()`, re-emitting `Locked` and immediately re-launching `BiometricPrompt` in a loop instead of keeping the Unlock screen visible for manual retry (`E06-REQ-03`) — **verdict: high**, **route: patch** — verified in `PasscodeAuthFragment.kt` and `PasscodeAuthViewModel.kt`; guard auto-launch with `hasAutoPrompted` so only manual `btn_unlock` taps re-launch after dismissal.
  - `PasscodeAuthViewModel.kt:34-38` — `onUnlockSucceeded()` calls `sessionRepository.setActiveProfile(profile)` with default `rememberDevice = false`, clearing `remembered_profile_id` that `EnsureImplicitLocalProfileUseCase()` persisted with `rememberDevice = true` — **verdict: medium**, **route: patch** — verified in `EnsureImplicitLocalProfileUseCase.kt:33` and `SessionRepositoryImpl.kt:18-25`; pass `rememberDevice = true`.
  - `FoodCatalogFtsTest.kt:44-58` — `assetCopy_containsAtLeast50000Foods()` opens the live WAL `food_catalog` database via framework `android.database.sqlite.SQLiteDatabase` while Room's `BundledSQLiteDriver` `db` is still open — **verdict: medium**, **route: patch** — verified in `FoodCatalogFtsTest.kt:27,48-56`; query row count via `BundledSQLiteDriver().open(...)` matching `CatalogCustomFoodPreserverTest.kt`.
  - `MainActivityBottomNavTest.kt:63-79` — `bottomNavVisibilityAndTabSwitchingMatchDestinationRules()` enables App Lock and asserts `passcodeAuthFragment` stays active on launch, which fails on any device without an enrolled OS screen lock due to `E06-REQ-04` self-healing fallback — **verdict: medium**, **route: patch** — verified in `MainActivityBottomNavTest.kt:63-75` and `PasscodeAuthFragment.kt:71-75`; gate the `passcodeAuthFragment` launch assertion on `BiometricManager.canAuthenticate(...) == BIOMETRIC_SUCCESS` (or start with App Lock OFF for unconditional tab/detail visibility checks and conditionally verify `passcodeAuthFragment` when credentials are enrolled).

## Design Notes

- **`BiometricPrompt` with `DEVICE_CREDENTIAL`**: `PromptInfo.Builder` must call `.setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)` and must NOT call `setNegativeButtonText(...)`. Track `isPromptShowing` in `PasscodeAuthFragment` so `onResume()` / LiveData re-emissions do not stack duplicate prompts; reset it in `onAuthenticationSucceeded`, `onAuthenticationError`, and `onDestroyView()`.
- **Settings `ON -> OFF` exemption**: Call `warmResumeLockGate.markExternalPickerLaunched()` immediately before `biometricPrompt.authenticate(promptInfo)` and `warmResumeLockGate.clearExternalPickerExemption()` in `onAuthenticationError` (and on success) so OEM biometric activities that briefly stop/restart `MainActivity` do not bounce the user to `PasscodeAuthFragment` mid-confirmation.
- **Test fakes extraction**: `FakeSharedPreferences` currently lives in `SharedPrefsPasscodeAttemptTrackerTest.kt` and `FakeAuthUserRepository`/`FakeSessionRepository` live in `AuthenticateUserUseCaseTest.kt`. Move them to dedicated files in `app/src/test/java/com/example/myfoodtracker/testutil/` (or their current packages to minimize import churn) before deleting those test files.
- **Instrumented test updates**: Update `AppDatabaseMigrationTest` (`periodLogDao().upsert` → `dailyEntryDao().saveDailyRecord` or raw SQL), `RecipeDaoTest` (`getIngredientsByRecipeId` → `getRecipesWithIngredientsByProfileId`), and `FoodCatalogFtsTest` (`countFoods`/`deleteFoodById` → raw SQL via `SupportSQLiteDatabase`) so dead DAO methods can be deleted cleanly without losing test coverage.

## Verification

**Commands:**
- `.\gradlew.bat testDebugUnitTest` -- expected: all JVM unit tests pass (including rewritten `PasscodeAuthViewModelTest` and updated `SettingsViewModelTest`) with zero compilation errors.
- `.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest` -- expected: debug APK and androidTest APK assemble cleanly with zero unresolved references or resource errors.

**Manual checks (if no CLI):**
- Physical Android 15+ device (per INV-4, no emulator): verify `docs/codebase-simplification-plan.md` checklist items 2–5 (App Lock `OFF` direct launch to Calendar; Settings `OFF -> ON` with/without enrolled screen lock; Settings `ON -> OFF` immediate `BiometricPrompt` cancel/confirm without bouncing to lock screen; cold-start, warm-resume, and "Lock App Now" unlock + Back-to-minimize) and run `.\gradlew.bat connectedDebugAndroidTest` on the physical device.
