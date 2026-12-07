---
ticket: 1
status: done
type: refactor
baseline_revision: 6a544360aee7526c65cb2558f4d815968dcec442
---

# Story 1.1: Offload PBKDF2 Passcode Hashing to Background Dispatcher

Status: done

<!-- Note: Validation is optional. Run validate-create-story for quality check before dev-story. -->

## Story

As a MyNotes user,
I want passcode verification and hashing to execute off the Android main UI thread,
so that unlocking the app and navigating to the main screen is instantaneous and stutter-free at 60fps.

## Acceptance Criteria

1. **Given** a user profile has a PBKDF2-hashed passcode stored locally (600,000 iterations via `PasscodeHasher.DEFAULT_ITERATIONS`)
   **When** the user submits a 4-digit PIN on `PasscodeAuthFragment` (or creates a profile PIN on `ProfileSetupFragment`)
   **Then** `PasscodeAuthViewModel` executes `AuthenticateUserUseCase` (and `ProfileSetupViewModel` executes `CreateProfileUseCase`) on `Dispatchers.Default` (injected `CoroutineDispatcher`) rather than the Android main UI thread.
2. **And** the main thread experiences `0ms` blocking from PBKDF2 iterations during Jetpack Navigation fragment transactions, while `PasscodeAuthState.Content(isAuthenticating = true)` / `ProfileSetupState.Loading` disables duplicate submissions and shows the existing progress indicator (`binding.progressBar`) cleanly.
3. **And** `PasscodeAuthViewModel` (and `ProfileSetupViewModel`) unit tests verify both successful unlock/creation, invalid passcode states, and lockout mapping using `kotlinx-coroutines-test` dispatchers (`StandardTestDispatcher` / `runTest` + `Dispatchers.setMain`) without touching `AppDatabase` directly.

## Tasks / Subtasks

- [x] Task 1: Add explicit Coroutines & Lifecycle ViewModel KTX dependencies (AC: #1, #3)
  - [x] Add `kotlinx-coroutines-android`, `kotlinx-coroutines-test` (`1.10.2`), and `androidx-lifecycle-viewmodel-ktx` (`2.8.7`) to `gradle/libs.versions.toml` and `app/build.gradle.kts`.
  - [x] Verify existing `.\gradlew.bat compileDebugSources` resolves cleanly.
- [x] Task 2: Offload `PasscodeAuthViewModel.authenticate` onto `Dispatchers.Default` (AC: #1, #2)
  - [x] Inject `private val backgroundDispatcher: CoroutineDispatcher = Dispatchers.Default` into `PasscodeAuthViewModel` (default parameter keeps `AppModule.kt` Koin wiring compatible without breaking existing callers).
  - [x] Guard against duplicate concurrent submissions (`if (currentState.isAuthenticating) return`).
  - [x] Keep fast synchronous pre-checks (`calculateLockoutRemaining`, 4-digit format check) on the main thread before emitting `isAuthenticating = true`.
  - [x] Launch `viewModelScope.launch` and execute `authenticateUserUseCase(selectedProfile.id, passcode, rememberDevice)` inside `withContext(backgroundDispatcher)`.
  - [x] After `withContext` returns on `Main`, verify `_state.value` is still `Content` for the same `selectedProfile.id` before emitting `Authenticated` or updating `Content` error/lockout state.
- [x] Task 3: Offload `ProfileSetupViewModel.createProfile` onto `Dispatchers.Default` (AC: #1, #2)
  - [x] Inject `private val backgroundDispatcher: CoroutineDispatcher = Dispatchers.Default` into `ProfileSetupViewModel`.
  - [x] Guard against duplicate submissions (`if (_state.value is ProfileSetupState.Loading) return`).
  - [x] After synchronous field validation and emitting `ProfileSetupState.Loading`, execute `createProfileUseCase(...)` inside `viewModelScope.launch` + `withContext(backgroundDispatcher)` and emit `Success` / `Error` on `Main`.
- [x] Task 4: Wire `PasscodeAuthFragment` loading feedback during background hashing (AC: #2)
  - [x] Update `PasscodeAuthFragment.observeViewModel()` (`PasscodeAuthState.Content` branch) so `binding.progressBar.visibility = if (state.isAuthenticating) View.VISIBLE else View.GONE` (previously hardcoded to `View.GONE`).
  - [x] Ensure `binding.btnUnlock.isEnabled = !state.isAuthenticating && state.lockoutRemainingSeconds == 0` remains intact and `onDestroyView()` continues to cancel `lockoutTimer` and clear `_binding = null`.
- [x] Task 5: Update & expand unit tests with `kotlinx-coroutines-test` (AC: #3)
  - [x] Update `PasscodeAuthViewModelTest.kt` to install `Dispatchers.setMain(testDispatcher)` / `Dispatchers.resetMain()`, pass `testDispatcher` as `backgroundDispatcher`, and wrap async `authenticate(...)` tests in `runTest` with `advanceUntilIdle()`.
  - [x] Add a test verifying `isAuthenticating == true` is emitted *before* the background coroutine completes, and that duplicate `authenticate()` calls while `isAuthenticating == true` are ignored.
  - [x] Add a test verifying stale auth completion is ignored if `selectProfile()` switches profiles while hashing is in flight.
  - [x] Update `ProfileSetupViewModelTest.kt` to use `Dispatchers.setMain` / `runTest` and verify `ProfileSetupState.Loading` -> `Success` / `Error` transitions and duplicate submission guard.
  - [x] Run `.\gradlew.bat compileDebugSources`, `.\gradlew.bat assembleDebug`, and `.\gradlew.bat testDebugUnitTest`.

### Review Findings

- [x] [Review][Decision] Scope of SettingsViewModelTest.kt fix вЂ” Resolved: Kept fix to preserve 100% green test suite [app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/SettingsViewModelTest.kt:537]
- [x] [Review][Patch] Fix permanent authenticating UI deadlock when profile is switched during in-flight authentication [app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/PasscodeAuthViewModel.kt:83-92,125]
- [x] [Review][Patch] Disable interactive profile selection, passcode input, and new profile button while state.isAuthenticating is true [app/src/main/java/com/example/myfoodtracker/presentation/ui/auth/PasscodeAuthFragment.kt:127-158]
- [x] [Review][Patch] Guard ProfileSetupViewModel against unhandled exceptions and discard stale results if resetState() was called [app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/ProfileSetupViewModel.kt:138-164]

## Dev Notes

### Why This Story Exists (Root Cause)
- `PasscodeHasher` (`app/src/main/java/com/example/myfoodtracker/domain/security/PasscodeHasher.kt`) uses `DEFAULT_ITERATIONS = 600_000` (OWASP 2026 PBKDF2-HMAC-SHA256).
- Currently, `PasscodeAuthViewModel.authenticate()` calls `authenticateUserUseCase(...)` synchronously on the Android main thread, which calls `UserRepositoryImpl.verifyPasscode()` -> `PasscodeHasher.verifyPasscode()` (600k iterations, plus another 600k iterations in `PasscodeHasher.hashPasscode()` if upgrading a legacy SHA-256 hash).
- Similarly, `ProfileSetupViewModel.createProfile()` calls `createProfileUseCase(...)` synchronously on the main thread, which calls `PasscodeHasher.hashPasscode(passcode)` (600k iterations).
- Executing 600kвЂ“1.2M PBKDF2 iterations on the main thread causes noticeable UI frame drops/stutter during unlock and navigation transitions.

### Architecture Compliance & Guardrails
- **AD-1 (Clean Architecture Layer Boundaries):** Keep `domain/` pure Kotlin with zero `android.*` or `androidx.*` imports. Do NOT move coroutine Android dispatchers into `AuthenticateUserUseCase` or `CreateProfileUseCase`; keep both UseCases synchronous (`operator fun invoke()`) and perform `withContext(backgroundDispatcher)` in the Presentation layer (`PasscodeAuthViewModel` and `ProfileSetupViewModel`).
- **AD-2 (Synchronous Room DB Access):** Do NOT convert `UserProfileDao` or `AppDatabase` queries to `suspend` functions. Keep `.allowMainThreadQueries()` on `AppDatabase` in `AppModule.kt`. Room/SQLite + `SharedPreferences` (`SharedPrefsPasscodeAttemptTracker`, `SharedPrefsSessionStorage`) are thread-safe when invoked from `Dispatchers.Default` via `withContext(backgroundDispatcher)`.
- **AD-5 (Fragment View Binding Lifecycle Safety):** `PasscodeAuthFragment` must continue nullifying `_binding = null` and cancelling `lockoutTimer` in `onDestroyView()`, and observing `LiveData` with `viewLifecycleOwner`.
- **AD-6 (Centralized Koin DI):** `AppModule.kt` registers `viewModel { PasscodeAuthViewModel(get(), get(), get(), get(), get()) }` and `viewModel { ProfileSetupViewModel(get()) }`. Using a default parameter `private val backgroundDispatcher: CoroutineDispatcher = Dispatchers.Default` in both ViewModel constructors keeps Koin wiring clean and zero-churn (or you may explicitly pass `Dispatchers.Default` in `AppModule.kt` if preferred).

### Existing Files to Touch (Current State & Required Changes)
1. `gradle/libs.versions.toml` & `app/build.gradle.kts` (**UPDATE**):
   - Currently lacks explicit `kotlinx-coroutines-android`, `kotlinx-coroutines-test`, and `androidx-lifecycle-viewmodel-ktx`.
   - Add `kotlinx-coroutines-android = "1.11.0"`, `kotlinx-coroutines-test = "1.11.0"` (in `testImplementation`), and `androidx-lifecycle-viewmodel-ktx` (e.g., `"2.8.7"` or matching current lifecycle).
2. `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/PasscodeAuthViewModel.kt` (**UPDATE**):
   - Current state: `authenticate()` runs `authenticateUserUseCase(...)` synchronously on main thread.
   - Change: Add `backgroundDispatcher: CoroutineDispatcher = Dispatchers.Default` constructor param; guard `if (currentState.isAuthenticating) return`; launch `viewModelScope.launch { ... }` wrapping `authenticateUserUseCase(...)` in `withContext(backgroundDispatcher)`; guard result emission against `selectedProfile.id` changes that occurred while hashing was in flight.
   - Preserve: `loadProfiles()`, `selectProfile()`, `clearError()`, `declineRestoredSession()`, `clearLockout()`, `calculateLockoutRemaining()`, and all `PasscodeAuthState` sealed classes.
3. `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/ProfileSetupViewModel.kt` (**UPDATE**):
   - Current state: `createProfile()` emits `ProfileSetupState.Loading` then calls `createProfileUseCase(...)` synchronously on main thread.
   - Change: Add `backgroundDispatcher: CoroutineDispatcher = Dispatchers.Default` constructor param; guard `if (_state.value is ProfileSetupState.Loading) return`; wrap `createProfileUseCase(...)` in `viewModelScope.launch` + `withContext(backgroundDispatcher)`.
4. `app/src/main/java/com/example/myfoodtracker/presentation/ui/auth/PasscodeAuthFragment.kt` (**UPDATE**):
   - Current state: Line 127 hardcodes `binding.progressBar.visibility = View.GONE` inside `is PasscodeAuthState.Content`.
   - Change: Set `binding.progressBar.visibility = if (state.isAuthenticating) View.VISIBLE else View.GONE`. Preserve `lockoutTimer` countdown, `RestoredSession` gate, and navigation actions (`nav_graph.xml` still routes `passcodeAuthFragment -> dashboardFragment` until Story 2.2/2.3 introduces `CalendarFragment`).
5. `app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/PasscodeAuthViewModelTest.kt` & `ProfileSetupViewModelTest.kt` (**UPDATE**):
   - Current state: Both use `InstantTaskExecutorRule()` and call `viewModel.authenticate(...)` / `viewModel.createProfile(...)` synchronously without `runTest`.
   - Change: Add `Dispatchers.setMain(testDispatcher)` / `Dispatchers.resetMain()` (`UnconfinedTestDispatcher` or `StandardTestDispatcher`), pass `testDispatcher` as `backgroundDispatcher`, wrap tests in `runTest`, and add concurrency/loading/profile-switch-mid-auth tests.

### Do-Not-Touch / Scope Boundaries
- Do **NOT** change `nav_graph.xml` destinations (`CalendarFragment` and optional passcode lock are Epic 2 Stories 2.2 & 2.3).
- Do **NOT** modify `PasscodeHasher.kt` iteration count (`DEFAULT_ITERATIONS = 600_000`) or hash format (`pbkdf2$<iterations>$<salt>$<hash>`).
- Do **NOT** modify `AuthenticateUserUseCase.kt` or `CreateProfileUseCase.kt` signatures to `suspend` unless strictly necessary вЂ” keeping them synchronous avoids breaking `AuthenticateUserUseCaseTest.kt`, `CreateProfileUseCaseTest.kt`, and AD-2/AD-4 conventions.

### Testing & Verification Standards
- **Unit tests:** Mock/fake repository interfaces (`FakeAuthUserRepository`, `FakeSessionRepository`, `FakePasscodeAttemptStore`, `FakeUserRepository`) вЂ” never `AppDatabase` or concrete Room DAOs.
- **Commands:** Run `.\gradlew.bat compileDebugSources` and `.\gradlew.bat testDebugUnitTest`.
- **No Emulator Policy:** Do NOT launch or run the Android emulator. Note any manual on-device UI/60fps verification steps in completion notes for the user.

### Project Structure Notes

- All modified files align with existing `presentation/viewmodel/`, `presentation/ui/auth/`, and `test/.../presentation/viewmodel/` paths.
- No new packages or Room schema changes required.

### References

- [Source: `_bmad-output/initiative-mynotes/archive-v6/epics.md#Story 1.1: Offload PBKDF2 Passcode Hashing to Background Dispatcher`]
- [Source: `_bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md#AD-1, AD-2, AD-4, AD-5, AD-6`]
- [Source: `_bmad-output/project-context.md#Critical Implementation Rules`]
- [Source: `app/src/main/java/com/example/myfoodtracker/domain/security/PasscodeHasher.kt`]
- [Source: `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/PasscodeAuthViewModel.kt`]
- [Source: `app/src/main/java/com/example/myfoodtracker/presentation/ui/auth/PasscodeAuthFragment.kt`]

## Dev Agent Record

### Agent Model Used

Gemini 4 Hydrogen (Medium)

### Debug Log References

- `.\gradlew.bat compileDebugSources`: BUILD SUCCESSFUL
- `.\gradlew.bat testDebugUnitTest --tests "com.example.myfoodtracker.presentation.viewmodel.PasscodeAuthViewModelTest" --tests "com.example.myfoodtracker.presentation.viewmodel.ProfileSetupViewModelTest"`: BUILD SUCCESSFUL
- `.\gradlew.bat testDebugUnitTest assembleDebug`: `assembleDebug` BUILD SUCCESSFUL; 430 unit tests ran, 429 passed, 1 pre-existing unrelated failure (`SettingsViewModelTest > export_withWaterLogsOnly_emitsReadyState`, also present on baseline commit `6a54436`).

### Completion Notes List

- Added `kotlinx-coroutines-android:1.10.2`, `kotlinx-coroutines-test:1.10.2`, and `androidx-lifecycle-viewmodel-ktx:2.8.7` to `gradle/libs.versions.toml` and `app/build.gradle.kts`.
- Offloaded `AuthenticateUserUseCase` execution in `PasscodeAuthViewModel.authenticate()` onto injected `backgroundDispatcher: CoroutineDispatcher = Dispatchers.Default` via `viewModelScope.launch` + `withContext(backgroundDispatcher)`, with duplicate-submission and profile-switch guards.
- Offloaded `CreateProfileUseCase` execution in `ProfileSetupViewModel.createProfile()` onto injected `backgroundDispatcher: CoroutineDispatcher = Dispatchers.Default`, with duplicate-submission guard.
- Updated `PasscodeAuthFragment` to toggle `binding.progressBar` visibility from `state.isAuthenticating`.
- Updated `PasscodeAuthViewModelTest` and `ProfileSetupViewModelTest` to use `StandardTestDispatcher` + `runTest`, verifying loading states, duplicate submission guards, stale profile-switch ignore behavior, successful auth/creation, invalid passcode, and lockout mapping.
- **Manual Testing Notice (No-Emulator Policy):** On-device UI verification of smooth 60fps unlock/navigation transition and `ProgressBar` visibility during PBKDF2 hashing should be performed manually on a physical Android device.

### File List

- `gradle/libs.versions.toml`
- `app/build.gradle.kts`
- `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/PasscodeAuthViewModel.kt`
- `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/ProfileSetupViewModel.kt`
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/auth/PasscodeAuthFragment.kt`
- `app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/PasscodeAuthViewModelTest.kt`
- `app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/ProfileSetupViewModelTest.kt`
- `_bmad-output/implementation-artifacts/1-1-offload-pbkdf2-passcode-hashing-to-background-dispatcher.md`
- `_bmad-output/initiative-mynotes/archive-v6/sprint-status.yaml`

### Change Log

- 2026-11-15: Implemented Story 1.1 (offloaded PBKDF2 passcode verification and profile creation hashing to `Dispatchers.Default`, wired `PasscodeAuthFragment` progress indicator, and added coroutine unit tests).
