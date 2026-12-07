---
ticket: 3
status: done
type: feature
baseline_revision: e7e7a94eba2ce5149d6121cee6b2e0e8d191f6b1
---

# Story 2.3: Optional Passcode Lock & Implicit Single Local Profile

Status: done

<!-- Note: Validation is optional. Run validate-create-story for quality check before dev-story. -->

## Story

As a MyNotes user,
I want Passcode Lock to be optional (off by default) with a simple toggle in Settings to enable or disable a 4-digit PIN,
so that I can open my journal immediately without friction, or enable local PIN protection whenever I want privacy.

## Acceptance Criteria

1. **Given** Passcode Lock is OFF (default state on fresh or migrated install)
   **When** the user launches the app
   **Then** `PasscodeAuthFragment` (still `nav_graph` `startDestination`) auto-loads the implicit single local profile (creating one if `users` is empty) and routes directly to `Calendar / Notes` (`calendarFragment`) without showing a profile setup or lock screen.
2. **When** the user toggles Passcode Lock ON in `Settings & Data`
   **Then** a Set 4-digit PIN + Confirm PIN dialog validates matching 4-digit PINs (showing inline `{colors.danger}` error on mismatch or invalid length without enabling lock) before hashing on `Dispatchers.Default`, saving the hash, and enabling Passcode Lock.
3. **When** Passcode Lock is ON
   **Then** cold start and warm-resume (`MainActivity.onStart`) display `PasscodeAuthFragment` (4 `12dp` PIN dots, 3x4 `>= 48dp` numeric keypad, Bottom Navigation Bar & top app bar hidden), **exempting** in-flight Android SAF `OpenDocument` / `CreateDocument` file pickers and share sheets.
4. **And** pressing Android Back on `PasscodeAuthFragment` exits/minimizes the app (`moveTaskToBack(true)`) without revealing underlying screens, and an incorrect PIN highlights dots in `{colors.danger}` with `"Incorrect passcode."`.
5. **When** the user toggles Passcode Lock OFF in `Settings & Data`
   **Then** the user must verify their current 4-digit PIN (off the main thread via `Dispatchers.Default`) before the lock is disabled; an incorrect PIN keeps Passcode Lock ON and displays an inline `{colors.danger}` error.

## Tasks / Subtasks

- [x] Task 1: Add Passcode Lock state & Warm-Resume SAF exemption stores + `UserRepository` hash update (AC: #1, #2, #3, #5)
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/repository/PasscodeLockStore.kt` interface (`isPasscodeLockEnabled(): Boolean`, `setPasscodeLockEnabled(enabled: Boolean)`).
  - [x] Create `app/src/main/java/com/example/myfoodtracker/data/local/SharedPrefsPasscodeLockStore.kt` backed by `SharedPreferences` (`auth_session_prefs`), defaulting `isPasscodeLockEnabled()` to `false` and using `.commit()` on writes so lock state survives abrupt process death.
  - [x] Create `app/src/main/java/com/example/myfoodtracker/presentation/navigation/WarmResumeLockGate.kt` (or `SafPickerExemptionStore`) as a lightweight `single` helper in Koin (`markExternalPickerLaunched()`, `consumeExternalPickerExemption(): Boolean`, `shouldLockOnWarmResume(): Boolean`) so `SettingsFragment` can exempt in-flight SAF `OpenDocument` / `CreateDocument` and Sharesheet intents across configuration changes.
  - [x] Add `updatePasscodeHash(profileId: String, passcodeHash: String)` to `UserRepository.kt` and implement it in `UserRepositoryImpl.kt` delegating to existing `UserProfileDao.updatePasscodeHash(id, hash)`.
  - [x] Register `PasscodeLockStore` and `WarmResumeLockGate` in `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt`.

- [x] Task 2: Create Implicit Local Profile & Passcode Toggle UseCases (AC: #1, #2, #5)
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/usecase/EnsureImplicitLocalProfileUseCase.kt` (`operator fun invoke(): UserProfile`):
    - Reads `userRepository.getProfiles()`.
    - If non-empty, selects the primary profile (preferring `sessionRepository.getRememberedProfileId()` match if present, else `profiles.first()`), activates it via `sessionRepository.setActiveProfile(profile, rememberDevice = false)`, and returns it.
    - If empty (fresh install), creates a single implicit local profile (e.g., `username = "MyNotes"`, placeholder non-4-digit hash `""`, default `DailyGoal()`) via `userRepository.createProfile(...)`, activates it in `SessionRepository`, and returns it.
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/usecase/EnablePasscodeLockUseCase.kt` (`operator fun invoke(profileId: String, pin: String, confirmPin: String): Result<Unit>`):
    - Validates `pin.length == 4 && pin.all { it.isDigit() }` and `pin == confirmPin`.
    - Hashes `pin` via `PasscodeHasher.hashPasscode(pin)`, updates `userRepository.updatePasscodeHash(profileId, hash)`, resets `attemptStore.reset(profileId)`, and calls `passcodeLockStore.setPasscodeLockEnabled(true)`.
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/usecase/DisablePasscodeLockUseCase.kt` (`operator fun invoke(profileId: String, currentPin: String): Result<Unit>`):
    - Validates `currentPin.length == 4 && currentPin.all { it.isDigit() }` and `userRepository.verifyPasscode(profileId, currentPin)`.
    - On success, calls `passcodeLockStore.setPasscodeLockEnabled(false)` and `attemptStore.reset(profileId)`; on failure, returns `Result.failure(IllegalArgumentException("Incorrect passcode."))`.
  - [x] Register all 3 UseCases as `factory` in `AppModule.kt`.

- [x] Task 3: Update `PasscodeAuthViewModel` and `PasscodeAuthFragment` with optional bypass & 3x4 PIN keypad UI (AC: #1, #3, #4)
  - [x] Update `PasscodeAuthViewModel.kt`:
    - Inject `PasscodeLockStore` and `EnsureImplicitLocalProfileUseCase`.
    - Add `PasscodeAuthState.Bypassed(val profile: UserProfile)` (or emit `Authenticated(profile)` when `!passcodeLockStore.isPasscodeLockEnabled()`).
    - In `loadProfiles()` (or `checkAuthRequirement()`):
      - If `!passcodeLockStore.isPasscodeLockEnabled()`, call `ensureImplicitLocalProfileUseCase()` and emit `PasscodeAuthState.Authenticated(profile)` immediately (zero PBKDF2 work, zero lock screen flash).
      - If `passcodeLockStore.isPasscodeLockEnabled()`, load/ensure the single local profile, check `LockoutPolicy` remaining wait via `attemptStore`, and emit `Content` for PIN entry.
    - Keep `authenticate(passcode)` executing `AuthenticateUserUseCase` on `backgroundDispatcher` (`Dispatchers.Default`, Story 1.1) and returning `"Incorrect passcode."` on mismatch.
  - [x] Redesign `app/src/main/res/layout/fragment_passcode_auth.xml` per `DESIGN.md` В§8 & `EXPERIENCE.md` В§8:
    - Full-screen `@color/surface_base` background.
    - Centered title (`@string/auth_title_enter_passcode`), 4 circular `12dp` PIN indicator dots (`dot_1`..`dot_4`, `@drawable/bg_pin_dot_*` for empty `@color/border_hairline`, filled `@color/period_confirmed`, error `@color/danger`), inline error label (`@color/danger`), and `ProgressBar` for background KDF verification.
    - 3x4 numeric keypad of `>= 48dp` (e.g., `64dp`) circular `@color/surface_raised` buttons (`1вЂ“9`, `0`, and backspace `ic_backspace`) using `@color/ink_primary` and `fontFeatureSettings="tnum"`.
  - [x] Update `PasscodeAuthFragment.kt`:
    - Wire keypad digit buttons (`0вЂ“9`) and backspace; auto-submit `viewModel.authenticate(pin)` when 4 digits are entered; disable keypad while `isAuthenticating` or `lockoutRemainingSeconds > 0`.
    - Highlight all 4 PIN dots in `@color/danger` and show `"Incorrect passcode."` (`@string/auth_error_incorrect_passcode`) on error; clear entered digits on next digit tap.
    - Register `OnBackPressedCallback(true)` in `onViewCreated` calling `requireActivity().moveTaskToBack(true)` so pressing Back exits/minimizes the app without revealing underlying screens.

- [x] Task 4: Add Warm-Resume Lock Gate & Toolbar Hiding in `MainActivity` (AC: #3)
  - [x] Update `MainActivity.kt`:
    - In `addOnDestinationChangedListener`, hide the top app bar (`supportActionBar?.hide()`) when `destination.id == R.id.passcodeAuthFragment` and show it (`supportActionBar?.show()`) on all other destinations (while keeping `BottomNavVisibility` hiding `bottomNav` and `bottomNavDivider`).
    - Track `wasStopped` in `onStop()` / `onStart()`: on `onStart()`, if `wasStopped` is `true` AND `passcodeLockStore.isPasscodeLockEnabled()` is `true` AND `!warmResumeLockGate.consumeExternalPickerExemption()` AND `navController.currentDestination?.id != R.id.passcodeAuthFragment`, clear `sessionRepository.clearSession()` and navigate to `R.id.passcodeAuthFragment` with `popUpTo(R.id.nav_graph) { inclusive = true }`.
    - Reset `wasStopped = false` in `onStart()` (and skip locking on `isChangingConfigurations`).

- [x] Task 5: Add Passcode Lock Toggle & PIN Dialogs in `SettingsFragment` / `SettingsViewModel` (AC: #2, #3, #5)
  - [x] Update `app/src/main/res/layout/fragment_settings.xml` and create `app/src/main/res/layout/dialog_passcode_pin.xml`:
    - Add a **Security / Passcode Lock** card (`@color/surface_raised`, `@color/border_hairline` `1dp` stroke) with `MaterialSwitch` (`@+id/switch_passcode_lock`, `@color/period_confirmed` active tint) and calm subtitle.
    - Hide `btn_settings_logout` when Passcode Lock is OFF (or show `"Lock App"` only when Passcode Lock is ON) so users aren't confused by a no-op logout when lock is disabled.
    - Create `dialog_passcode_pin.xml` supporting both Set+Confirm 4-digit PIN mode and Verify Current 4-digit PIN mode with inline `@color/danger` error text.
  - [x] Update `SettingsViewModel.kt` and `SettingsUiState.kt`:
    - Expose `isPasscodeLockEnabled: Boolean` in `SettingsUiState` and a `PasscodeToggleResult` state/event (`Idle`, `Processing`, `Enabled`, `Disabled`, `Error(message)`).
    - Implement `enablePasscodeLock(pin, confirmPin)` and `disablePasscodeLock(currentPin)` running on `Dispatchers.Default` via `viewModelScope.launch`.
  - [x] Update `SettingsFragment.kt`:
    - Arm `warmResumeLockGate.markExternalPickerLaunched()` right before launching `createDocumentLauncher`, `createBackupDocumentLauncher`, `openBackupDocumentLauncher`, and `startActivity(chooser)` (Sharesheet), and disarm/consume safely if launch throws.
    - Handle `switch_passcode_lock` clicks without letting the switch flip prematurely: open Set+Confirm PIN dialog when enabling, or Verify Current PIN dialog when disabling; keep dialog open on inline validation/incorrect PIN error; update switch only when `SettingsUiState.isPasscodeLockEnabled` updates.

- [x] Task 6: Update `AppModule`, Unit Tests, Instrumented Tests, and Run Build Verification (AC: #1вЂ“#5)
  - [x] Update `PasscodeAuthViewModelTest.kt` and `SettingsViewModelTest.kt` (plus new unit tests for `EnsureImplicitLocalProfileUseCase`, `EnablePasscodeLockUseCase`, `DisablePasscodeLockUseCase`, `SharedPrefsPasscodeLockStore`, and `WarmResumeLockGate`).
  - [x] Update `MainActivityBottomNavTest.kt` to cover Passcode Lock OFF (auto-routes to `calendarFragment`) and Passcode Lock ON (stays on `passcodeAuthFragment`, hides toolbar & bottom nav).
  - [x] Run `.\gradlew.bat compileDebugSources`, `.\gradlew.bat testDebugUnitTest`, `.\gradlew.bat assembleDebug`, and `.\gradlew.bat assembleDebugAndroidTest`.

### Review Findings

- [x] [Review][Patch] Stale `WarmResumeLockGate` exemption leaks across lock-state OFF (`&&` short-circuit) and translucent Sharesheet (`onStop()` not called) [app/src/main/java/com/example/myfoodtracker/MainActivity.kt:113]
- [x] [Review][Patch] `MainActivity.wasStopped` is lost across background configuration changes, bypassing warm-resume lock [app/src/main/java/com/example/myfoodtracker/MainActivity.kt:33]
- [x] [Review][Patch] Process death on `SettingsFragment` restores directly with null session and bypasses `PasscodeAuthFragment` [app/src/main/java/com/example/myfoodtracker/MainActivity.kt:105]
- [x] [Review][Patch] Migrated multi-profile installs lose active profile (`EnsureImplicitLocalProfileUseCase` wipes `rememberedProfileId`, `PasscodeAuthViewModel` hardcodes `profiles.first()` and emits `NoProfiles` when empty) [app/src/main/java/com/example/myfoodtracker/domain/usecase/EnsureImplicitLocalProfileUseCase.kt:20]
- [x] [Review][Patch] Restoring a pre-lock backup (`passcode_hash = ""`) while `PasscodeLockStore` is `true` causes permanent lockout [app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/PasscodeAuthViewModel.kt:53]
- [x] [Review][Patch] `DisablePasscodeLockUseCase` bypasses `LockoutPolicy` brute-force protection [app/src/main/java/com/example/myfoodtracker/domain/usecase/DisablePasscodeLockUseCase.kt:15]
- [x] [Review][Patch] `switch_passcode_lock` only registers `setOnClickListener`, allowing drag/swipe gestures to flip the switch without opening the PIN dialog [app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/SettingsFragment.kt:173]
- [x] [Review][Patch] `switch_passcode_lock` `app:trackTint="@color/period_confirmed"` renders solid crimson in OFF state instead of using a checked/unchecked `ColorStateList` [app/src/main/res/layout/fragment_settings.xml:116]
- [x] [Review][Patch] `SettingsViewModel` missing re-entrancy guard, uncaught exceptions in `Enable/DisablePasscodeLockUseCase`, and `UserProfileDao.updatePasscodeHash` missing 0-row update check [app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/SettingsViewModel.kt:84]
- [x] [Review][Patch] Cancelling PIN dialog during `PasscodeToggleState.Processing` does not cancel or block dismissal while PBKDF2 is running [app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/SettingsFragment.kt:186]
- [x] [Review][Patch] `PasscodeAuthFragment.onResume()` unconditionally clobbers in-flight PBKDF2 auth & `enteredPin`, and `lockoutTimer` ignores `lockoutRemainingSeconds == 0` on resume [app/src/main/java/com/example/myfoodtracker/presentation/ui/auth/PasscodeAuthFragment.kt:57]
- [x] [Review][Patch] Hardcoded English error strings passed from `SettingsViewModel`/UseCases instead of using localized `strings.xml` resources (`pin_dialog_error_length`, `pin_dialog_error_mismatch`) [app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/SettingsViewModel.kt:101]
- [x] [Review][Patch] Accessibility defects in `PasscodeAuthFragment` and `SettingsFragment` (`a11y_settings_logout` mismatch, unlabeled `switch_passcode_lock`, missing `accessibilityLiveRegion` on `tv_passcode_error`, `pin_dots_container` error description) [app/src/main/res/layout/fragment_settings.xml:57]
- [x] [Review][Patch] `MainActivityBottomNavTest` missing Passcode Lock OFF auto-routing test, toolbar-hiding assertion, and seeded `UserProfile` for Lock ON test [app/src/androidTest/java/com/example/myfoodtracker/presentation/MainActivityBottomNavTest.kt:30]
- [x] [Review][Dismissed] Warm-resume lock fires while on `profileSetupFragment`, discarding form input [app/src/main/java/com/example/myfoodtracker/MainActivity.kt:116] вЂ” ignored per user choice
- [x] [Review][Dismissed] Orphaned Koin binding `RestoreRememberedSessionUseCase` and dead `rememberDevice` param in `PasscodeAuthViewModel` [app/src/main/java/com/example/myfoodtracker/di/AppModule.kt:142] вЂ” ignored per user choice
- [x] [Review][Defer] `MaterialDatePicker` shown on `parentFragmentManager` is not dismissed when navigating away on warm-resume lock [app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/SettingsFragment.kt:562] вЂ” deferred, pre-existing

## Dev Notes

### Why This Story Exists (Root Cause & Goals)
- Currently `PasscodeAuthFragment` is a mandatory login gate requiring an existing profile + 4-digit PIN on every cold start, and `PasscodeAuthViewModel.loadProfiles()` redirects to `ProfileSetupFragment` when `users` is empty.
- Per `EXPERIENCE.md` В§8 and `review-passcode-nav.md`, MyNotes is a single-device app where **Passcode Lock is OFF by default**: first-time and migrated users land directly on `Calendar / Notes` via an implicit single local profile, while privacy-conscious users can toggle a 4-digit PIN lock ON/OFF in `Settings & Data`.

### Architecture Compliance & Guardrails
- **AD-13 (Auth Gate):** Keep `app:startDestination="@id/passcodeAuthFragment"` in `nav_graph.xml`. When Passcode Lock is OFF, `PasscodeAuthFragment` routes immediately to `calendarFragment` (`action_passcodeAuthFragment_to_calendarFragment` with `popUpTo="@id/passcodeAuthFragment"` `popUpToInclusive="true"`). This avoids modifying `content_main.xml` static XML inflation while keeping zero back-stack residue.
- **AD-1 & AD-4 (Clean Architecture & UseCases):** `PasscodeLockStore` is a pure Kotlin interface in `domain/repository/`; `SharedPrefsPasscodeLockStore` lives in `data/local/`. All new UseCases (`EnsureImplicitLocalProfileUseCase`, `EnablePasscodeLockUseCase`, `DisablePasscodeLockUseCase`) live in `domain/usecase/` with `operator fun invoke()` and `factory` Koin bindings in `AppModule.kt`.
- **Story 1.1 (Off-Main-Thread KDF):** `EnablePasscodeLockUseCase` (PBKDF2 hashing) and `DisablePasscodeLockUseCase` (PBKDF2 verification) MUST run on `Dispatchers.Default` inside `SettingsViewModel` (`viewModelScope.launch` + `withContext(backgroundDispatcher)`), never on the main thread.
- **AD-5 (View Binding Lifecycle):** Nullify `_binding = null` in `onDestroyView()`, observe `LiveData` with `viewLifecycleOwner`, and dismiss any PIN `AlertDialog` in `onDestroyView()` to prevent window leaks on rotation.
- **AD-10 (Nutrition Isolation):** Do NOT modify Nutrition DAOs, entities, `DashboardViewModel`, or `DashboardFragment` (its existing `activeProfile == null` guard remains intact as a safety net, and is satisfied by the implicit local profile).

### Existing Files to Touch (Current State & Required Changes)
1. `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/PasscodeAuthViewModel.kt` (**UPDATE**):
   - Current state: `loadProfiles()` checks `restoreRememberedSessionUseCase(profiles)`, emits `NoProfiles` if empty, or emits `Content(profiles, selectedProfile, ...)` with multi-profile support.
   - Change: Inject `PasscodeLockStore` and `EnsureImplicitLocalProfileUseCase`. When `!passcodeLockStore.isPasscodeLockEnabled()`, `loadProfiles()` ensures/activates the implicit local profile and emits `Authenticated(profile)` immediately. When enabled, ensures a profile exists and emits `Content` for single-profile PIN entry.
2. `app/src/main/java/com/example/myfoodtracker/presentation/ui/auth/PasscodeAuthFragment.kt` & `app/src/main/res/layout/fragment_passcode_auth.xml` (**UPDATE**):
   - Current state: Uses a `MaterialCardView` with `tilProfileSelector`, `etPasscode`, `cbRememberDevice`, `btnUnlock`, `btnAddNewProfile`, and `btnContinueAs`/`btnNotYou`.
   - Change: Replace with `DESIGN.md` В§8 full-screen `@color/surface_base` layout featuring 4 `12dp` circular PIN indicator dots (`border_hairline` empty, `period_confirmed` filled, `danger` error), `"Incorrect passcode."` error text, and a 3x4 `>= 48dp` circular `@color/surface_raised` numeric keypad (`tnum`). Add `OnBackPressedCallback` calling `requireActivity().moveTaskToBack(true)`. Keep `CountDownTimer` lockout countdown from Story 7.1 intact.
3. `app/src/main/java/com/example/myfoodtracker/MainActivity.kt` (**UPDATE**):
   - Current state: `onCreate()` sets up `AppBarConfiguration`, `bottomNav`, and `addOnDestinationChangedListener` (which only toggles `bottomNav` + `bottomNavDivider` visibility). No `onStart`/`onStop` warm-resume lock gate.
   - Change: Hide `supportActionBar` on `passcodeAuthFragment` (`supportActionBar?.hide()` / `show()`). Add `onStop()` / `onStart()` warm-resume lock check gated by `passcodeLockStore.isPasscodeLockEnabled()` and `!warmResumeLockGate.consumeExternalPickerExemption()` (ignoring `isChangingConfigurations`).
4. `app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/SettingsFragment.kt`, `SettingsViewModel.kt`, `SettingsUiState.kt`, `fragment_settings.xml` (**UPDATE**):
   - Current state: `SettingsFragment` hosts Export (`CreateDocument` + Sharesheet), Backup/Restore (`CreateDocument` + `OpenDocument`), and Logout (`btnSettingsLogout`). `SettingsViewModel` takes `(exportLogsUseCase, sessionRepository, backupDatabaseUseCase, logoutUseCase)`.
   - Change: Add Passcode Lock `MaterialSwitch` card in `fragment_settings.xml`; add Set+Confirm PIN and Verify Current PIN dialogs in `SettingsFragment`; arm `warmResumeLockGate.markExternalPickerLaunched()` before all SAF/chooser launches; hide `btn_settings_logout` when Passcode Lock is OFF; wire `EnablePasscodeLockUseCase` & `DisablePasscodeLockUseCase` in `SettingsViewModel` on `Dispatchers.Default`.
5. `app/src/main/java/com/example/myfoodtracker/domain/repository/UserRepository.kt` & `data/repository/UserRepositoryImpl.kt` (**UPDATE**):
   - Current state: `UserProfileDao.updatePasscodeHash(id, hash)` already exists, but `UserRepository` does not expose it.
   - Change: Add `updatePasscodeHash(profileId: String, passcodeHash: String)` to `UserRepository` and delegate to `userProfileDao.updatePasscodeHash`.
6. `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt` (**UPDATE**):
   - Register `PasscodeLockStore`, `WarmResumeLockGate`, `EnsureImplicitLocalProfileUseCase`, `EnablePasscodeLockUseCase`, `DisablePasscodeLockUseCase`, and update `PasscodeAuthViewModel` / `SettingsViewModel` factories.

### New Files to Create
1. `app/src/main/java/com/example/myfoodtracker/domain/repository/PasscodeLockStore.kt`
2. `app/src/main/java/com/example/myfoodtracker/data/local/SharedPrefsPasscodeLockStore.kt`
3. `app/src/main/java/com/example/myfoodtracker/presentation/navigation/WarmResumeLockGate.kt`
4. `app/src/main/java/com/example/myfoodtracker/domain/usecase/EnsureImplicitLocalProfileUseCase.kt`
5. `app/src/main/java/com/example/myfoodtracker/domain/usecase/EnablePasscodeLockUseCase.kt`
6. `app/src/main/java/com/example/myfoodtracker/domain/usecase/DisablePasscodeLockUseCase.kt`
7. `app/src/main/res/layout/dialog_passcode_pin.xml`
8. `app/src/main/res/drawable/bg_pin_dot_empty.xml`, `bg_pin_dot_filled.xml`, `bg_pin_dot_error.xml`, `bg_keypad_button.xml` (or `ic_backspace.xml`)
9. Unit tests for new UseCases, `SharedPrefsPasscodeLockStore`, and `WarmResumeLockGate` in `app/src/test/java/com/example/myfoodtracker/`.

### Scope Boundaries & Do-Not-Touch Rules
- Do **NOT** implement the Month Calendar Grid, Period Pill Bars, or `DailyEntryBottomSheet` (Epic 3).
- Do **NOT** implement Cycle Baseline or Anomaly settings UI (Epic 4).
- Do **NOT** modify `AppDatabase` schema or `FoodCatalogDatabase`.
- Do **NOT** modify `ProfileSetupFragment` unless needed for backward-compatible compilation; it is simply bypassed on startup.

### Previous Story Intelligence (Stories 1.1, 2.1, 2.2)
- `testDebugUnitTest` has 444 passing tests as of Story 2.2; keep all existing tests green and update `PasscodeAuthViewModelTest` / `SettingsViewModelTest` / `MainActivityBottomNavTest` for the new constructor params and optional lock behavior.
- Warm MyNotes color tokens (`surface_base`, `surface_raised`, `border_hairline`, `period_confirmed`, `ink_primary`, `ink_secondary`, `danger`) are already defined in `res/values/colors.xml` and `res/values-night/colors.xml`.
- `MainActivityBottomNavTest` currently launches `MainActivity` expecting `passcodeAuthFragment` to be the start destination; when Passcode Lock is OFF by default, `PasscodeAuthFragment` will auto-route to `calendarFragment`, so update `MainActivityBottomNavTest` to test both Lock OFF (auto-lands on `calendarFragment`) and Lock ON (stays on `passcodeAuthFragment` with toolbar & bottom nav hidden).

### Testing & Verification Standards
- **Automated Verification:**
  - Run `.\gradlew.bat compileDebugSources`
  - Run `.\gradlew.bat testDebugUnitTest`
  - Run `.\gradlew.bat assembleDebug` and `.\gradlew.bat assembleDebugAndroidTest`
- **No Emulator Policy:**
  - Do NOT launch or run the Android emulator. Document `MainActivityBottomNavTest` and manual on-device checks (cold start bypass, Set+Confirm PIN dialog, cold/warm-resume lock, SAF picker exemption, Back button minimize, Verify PIN to disable) in Completion Notes.

### References
- [Source: `_bmad-output/planning-artifacts/epics.md#Story 2.3: Optional Passcode Lock & Implicit Single Local Profile`]
- [Source: `_bmad-output/planning-artifacts/architecture/architecture-MyFoodTracker-2026-09-06/ARCHITECTURE-SPINE.md#AD-1, AD-4, AD-5, AD-6, AD-10, AD-13`]
- [Source: `_bmad-output/planning-artifacts/ux-designs/ux-MyFoodTracker-2026-09-06/DESIGN.md#8. Passcode Lock Screen, #9. Settings & Data Controls`]
- [Source: `_bmad-output/planning-artifacts/ux-designs/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md#8. Passcode Lock Screen, #9. Settings & Data Controls, State Patterns`]
- [Source: `_bmad-output/planning-artifacts/ux-designs/ux-MyFoodTracker-2026-09-06/review-passcode-nav.md`]
- [Source: `_bmad-output/implementation-artifacts/2-2-3-tab-bottom-navigation-architecture-and-preserved-nutrition-isolation.md`]

## Dev Agent Record

### Agent Model Used

Gemini 4 Hydrogen (Medium)

### Debug Log References

- `.\gradlew.bat compileDebugSources testDebugUnitTest assembleDebug assembleDebugAndroidTest`: BUILD SUCCESSFUL in 31s; `tests=455 failures=0 errors=0 skipped=0`.

### Completion Notes List

- Implemented `PasscodeLockStore` / `SharedPrefsPasscodeLockStore` (defaulting to `false`, persisted with `.commit()`) and `WarmResumeLockGate` (Koin `single` to survive configuration changes during in-flight SAF/Sharesheet pickers).
- Added `UserRepository.updatePasscodeHash` delegating to `UserProfileDao.updatePasscodeHash`, plus `EnsureImplicitLocalProfileUseCase`, `EnablePasscodeLockUseCase`, and `DisablePasscodeLockUseCase`.
- Updated `PasscodeAuthViewModel` and `PasscodeAuthFragment` (`fragment_passcode_auth.xml` + `bg_pin_dot_*`, `bg_keypad_button`, `ic_backspace`) so Passcode Lock OFF auto-loads the implicit single local profile and routes directly to `calendarFragment`, while Passcode Lock ON renders the 4-dot `12dp` PIN indicator, 3x4 `68dp` circular `tnum` keypad, `"Incorrect passcode."` error state, and `OnBackPressedCallback` minimizing the app via `moveTaskToBack(true)`.
- Added warm-resume lock gate (`onStop` / `onStart`) and `PasscodeAuthFragment` toolbar hiding (`supportActionBar?.hide()`) in `MainActivity.kt`, exempting in-flight SAF `OpenDocument` / `CreateDocument` and Sharesheet intents armed in `SettingsFragment.kt`.
- Added Passcode Lock `MaterialSwitch` and Set+Confirm / Verify Current PIN dialogs (`dialog_passcode_pin.xml`) in `SettingsFragment` / `SettingsViewModel` running PBKDF2 hashing/verification on `Dispatchers.Default`.
- Added unit tests (`SharedPrefsPasscodeLockStoreTest`, `WarmResumeLockGateTest`, `PasscodeLockUseCasesTest`) and updated `PasscodeAuthViewModelTest`, `SettingsViewModelTest`, `CreateProfileUseCaseTest`, `AuthenticateUserUseCaseTest`, and `MainActivityBottomNavTest`.
- **Manual Testing Notice (No-Emulator Policy):** `MainActivityBottomNavTest` and manual on-device UI/lifecycle flows (fresh launch bypass to Calendar/Notes, Set+Confirm PIN dialog, cold-start & warm-resume lock, SAF picker exemption, Back button minimize, Verify Current PIN to disable) were compiled (`assembleDebug`, `assembleDebugAndroidTest`) but not executed on an emulator per project policy; please run `connectedDebugAndroidTest` and verify on a physical Android device.

### File List

- `app/src/main/java/com/example/myfoodtracker/MainActivity.kt`
- `app/src/main/java/com/example/myfoodtracker/data/local/SharedPrefsPasscodeLockStore.kt`
- `app/src/main/java/com/example/myfoodtracker/data/repository/UserRepositoryImpl.kt`
- `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt`
- `app/src/main/java/com/example/myfoodtracker/domain/repository/PasscodeLockStore.kt`
- `app/src/main/java/com/example/myfoodtracker/domain/repository/UserRepository.kt`
- `app/src/main/java/com/example/myfoodtracker/domain/usecase/DisablePasscodeLockUseCase.kt`
- `app/src/main/java/com/example/myfoodtracker/domain/usecase/EnablePasscodeLockUseCase.kt`
- `app/src/main/java/com/example/myfoodtracker/domain/usecase/EnsureImplicitLocalProfileUseCase.kt`
- `app/src/main/java/com/example/myfoodtracker/presentation/navigation/WarmResumeLockGate.kt`
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/auth/PasscodeAuthFragment.kt`
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/SettingsFragment.kt`
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/model/SettingsUiState.kt`
- `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/PasscodeAuthViewModel.kt`
- `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/SettingsViewModel.kt`
- `app/src/main/res/drawable/bg_keypad_button.xml`
- `app/src/main/res/drawable/bg_pin_dot_empty.xml`
- `app/src/main/res/drawable/bg_pin_dot_error.xml`
- `app/src/main/res/drawable/bg_pin_dot_filled.xml`
- `app/src/main/res/drawable/ic_backspace.xml`
- `app/src/main/res/layout/dialog_passcode_pin.xml`
- `app/src/main/res/layout/fragment_passcode_auth.xml`
- `app/src/main/res/layout/fragment_settings.xml`
- `app/src/main/res/values/strings.xml`
- `app/src/test/java/com/example/myfoodtracker/data/local/SharedPrefsPasscodeLockStoreTest.kt`
- `app/src/test/java/com/example/myfoodtracker/domain/usecase/AuthenticateUserUseCaseTest.kt`
- `app/src/test/java/com/example/myfoodtracker/domain/usecase/CreateProfileUseCaseTest.kt`
- `app/src/test/java/com/example/myfoodtracker/domain/usecase/PasscodeLockUseCasesTest.kt`
- `app/src/test/java/com/example/myfoodtracker/presentation/navigation/WarmResumeLockGateTest.kt`
- `app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/PasscodeAuthViewModelTest.kt`
- `app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/SettingsViewModelTest.kt`
- `app/src/androidTest/java/com/example/myfoodtracker/presentation/MainActivityBottomNavTest.kt`
- `_bmad-output/implementation-artifacts/2-3-optional-passcode-lock-and-implicit-single-local-profile.md`
- `_bmad-output/implementation-artifacts/sprint-status.yaml`

### Change Log

- 2026-11-28: Implemented Story 2.3 (optional Passcode Lock defaulting OFF with implicit single local profile, 3x4 PIN keypad lock screen, warm-resume lock gate with SAF/Sharesheet exemption, and Settings PIN enable/disable dialogs).
