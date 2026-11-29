# Passcode & Startup Navigation Review — MyNotes (MyFoodTracker)

**Reviewed:** 2026-11-13  
**Scope:** Feasibility of toggling the Passcode Lock Screen ON/OFF and changing the app's first screen (`Calendar / Notes` vs. `PasscodeAuthFragment`), codebase friction in the current Android implementation, and gaps in `EXPERIENCE.md`.

---

## 1. Direct Answer on Feasibility

**Yes — Jetpack Navigation fully supports switching the first screen dynamically when Passcode Lock is ON vs. OFF.**

There are two standard Android Jetpack Navigation patterns to achieve this:

### Pattern A: Dynamic `startDestination` via `NavInflater` in `MainActivity.onCreate()`
Instead of binding `app:navGraph` statically in XML, `MainActivity.onCreate()` inflates the graph programmatically (only when `savedInstanceState == null` so configuration changes don't reset navigation) and sets `startDestination` based on whether Passcode Lock is enabled:

```kotlin
if (savedInstanceState == null) {
    val navGraph = navController.navInflater.inflate(R.navigation.nav_graph)
    navGraph.setStartDestination(
        if (isPasscodeEnabled) R.id.passcodeAuthFragment else R.id.calendarNotesFragment
    )
    navController.graph = navGraph
}
```

### Pattern B: Fixed `startDestination` on `Calendar / Notes` + Conditional Redirect
Keep `app:startDestination="@id/calendarNotesFragment"` in `nav_graph.xml`. On launch (or in the landing fragment / `MainActivity.onStart()`), if Passcode Lock is ON and the session is locked, immediately navigate to `PasscodeAuthFragment`.

### Comparison & Recommendation

| Dimension | Pattern A (Dynamic `startDestination`) | Pattern B (Fixed `Calendar / Notes` + Redirect) |
|---|---|---|
| **Back-stack** | **Cleanest on cold start.** When Passcode is OFF, `Calendar / Notes` is the true root. When Passcode is ON, `PasscodeAuthFragment` is the root and `popUpTo` removes it on unlock. | Risk of a 1-frame flash of `Calendar / Notes` before redirect unless masked by SplashScreen API. Requires explicit `OnBackPressedCallback` on `PasscodeAuthFragment` so Back doesn't return to `Calendar / Notes`. |
| **`BottomNavigationView` visibility** | Works cleanly with a single `addOnDestinationChangedListener` in `MainActivity` that sets `bottomNav.isVisible = dest.id in topLevelTabs`. Zero cold-start flicker. | Same listener works, but if `Calendar / Notes` renders for 1 frame before redirecting, `BottomNavigationView` may briefly flash. |
| **Warm-resume** | `onCreate()` only runs on cold start / process death. **Warm-resume still requires a lifecycle check** (e.g., `onStart()` / `ProcessLifecycleOwner`) to push `PasscodeAuthFragment` when returning from background. | Unifies cold-start and warm-resume into a single lock-gate check. |

**Verdict:** Use a **hybrid approach** — **Pattern A** (`navInflater.inflate` + `graph.setStartDestination(...)`) for cold-start so there is zero UI flash and a clean root back-stack, paired with a **lifecycle warm-resume gate** (`onStart()` / `ProcessLifecycleOwner`) that pushes `PasscodeAuthFragment` only when Passcode Lock is ON and the session is locked (with an exemption for in-app system pickers like `OpenDocument` / `CreateDocument`).

---

## 2. Current Codebase Friction & Gaps

Inspection of the current codebase shows several places where `passcodeAuthFragment` is hardcoded as the mandatory 1st screen and entry gate:

1. **Static XML graph inflation in [`content_main.xml`](file:///c:/Users/Xenae/Documents/source/repos/AndroidStudioProjects/MyFoodTracker/app/src/main/res/layout/content_main.xml#L18)**
   - `FragmentContainerView` sets `app:navGraph="@navigation/nav_graph"`, which auto-inflates the graph with the XML `startDestination` before `MainActivity.onCreate()` can swap it. To use Pattern A cleanly, remove `app:navGraph` from XML and set `navController.graph` in `MainActivity.onCreate()` (guarded by `savedInstanceState == null`).

2. **Hardcoded `startDestination` and `popUpTo` targets in [`nav_graph.xml`](file:///c:/Users/Xenae/Documents/source/repos/AndroidStudioProjects/MyFoodTracker/app/src/main/res/navigation/nav_graph.xml#L6)**
   - `app:startDestination="@id/passcodeAuthFragment"` (L6) forces the lock screen on every launch.
   - `action_passcodeAuthFragment_to_dashboardFragment` (L18–19) and `action_profileSetupFragment_to_dashboardFragment` (L29–30) both specify `app:popUpTo="@id/passcodeAuthFragment"` + `app:popUpToInclusive="true"`. If `passcodeAuthFragment` is not on the back stack (e.g., Passcode is OFF, or `ProfileSetupFragment` was opened directly), `popUpTo="@id/passcodeAuthFragment"` will fail to pop `profileSetupFragment`.

3. **Toolbar, menu, and `AppBarConfiguration` in [`MainActivity.kt`](file:///c:/Users/Xenae/Documents/source/repos/AndroidStudioProjects/MyFoodTracker/app/src/main/java/com/example/myfoodtracker/MainActivity.kt#L41-L74)**
   - `AppBarConfiguration(setOf(R.id.passcodeAuthFragment, R.id.dashboardFragment))` (L41–43) treats `passcodeAuthFragment` as a top-level tab/root alongside `dashboardFragment`, and no `BottomNavigationView` is wired yet.
   - `onCreateOptionsMenu` (L47–51) inflates `menu_main.xml` (`action_settings`) on **all** screens including `passcodeAuthFragment`; `openSettings()` (L70–74) only suppresses navigation if `currentDestination?.id != R.id.dashboardFragment`. A `DestinationChangedListener` should hide the toolbar (or menu) and `BottomNavigationView` on `passcodeAuthFragment`.

4. **Mandatory active-session guard in [`DashboardFragment.kt`](file:///c:/Users/Xenae/Documents/source/repos/AndroidStudioProjects/MyFoodTracker/app/src/main/java/com/example/myfoodtracker/presentation/ui/dashboard/DashboardFragment.kt#L77-L81)**
   - `onViewCreated()` checks `if (sessionRepository.getActiveProfile() == null)` and immediately navigates to `passcodeAuthFragment`. If Passcode Lock is OFF and the app launches directly into `Calendar / Notes` (or `DashboardFragment`), this guard will bounce the user back to the lock screen unless a default local profile/session is auto-loaded when Passcode Lock is OFF.

5. **Mandatory profile & PIN creation in [`PasscodeAuthFragment.kt`](file:///c:/Users/Xenae/Documents/source/repos/AndroidStudioProjects/MyFoodTracker/app/src/main/java/com/example/myfoodtracker/presentation/ui/auth/PasscodeAuthFragment.kt#L113-L125), [`PasscodeAuthViewModel.kt`](file:///c:/Users/Xenae/Documents/source/repos/AndroidStudioProjects/MyFoodTracker/app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/PasscodeAuthViewModel.kt#L45-L62), and [`ProfileSetupViewModel.kt`](file:///c:/Users/Xenae/Documents/source/repos/AndroidStudioProjects/MyFoodTracker/app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/ProfileSetupViewModel.kt#L56-L59)**
   - When no profiles exist, `PasscodeAuthViewModel.loadProfiles()` emits `NoProfiles`, redirecting to `ProfileSetupFragment`.
   - `ProfileSetupViewModel.createProfile()` requires a 4-digit passcode (`passcode.length != 4 || !passcode.all { it.isDigit() }`). In MyNotes, where Passcode Lock is OFF by default and `Calendar / Notes` is the 1st screen, first-time users cannot be forced through `ProfileSetupFragment` with a mandatory PIN.

---

## 3. UX Spine (`EXPERIENCE.md`) Findings

Review of [`EXPERIENCE.md`](file:///c:/Users/Xenae/Documents/source/repos/AndroidStudioProjects/MyFoodTracker/_bmad-output/planning-artifacts/ux-designs/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md) surfaced **6 gaps** (0 critical, 3 high, 2 medium, 1 low):

| Severity | Finding | Details & Recommendation |
|---|---|---|
| **high** | **No PIN setup flow when toggling Passcode Lock ON** | `EXPERIENCE.md` (L27, L34, L96–97) states Passcode Lock is OFF by default and enabled in `Settings & Data`, but defines no flow for creating/confirming a 4-digit PIN when a first-time user toggles Passcode ON. **Fix:** Require a "Set 4-digit PIN" + "Confirm PIN" sheet/dialog before committing the ON state. |
| **high** | **No current-PIN verification when toggling Passcode Lock OFF** | `EXPERIENCE.md` does not require entering the current 4-digit PIN to disable Passcode Lock in `Settings & Data`. Without this, anyone with brief access to an unlocked device can permanently turn off the lock. **Fix:** Prompt for the current PIN before toggling Passcode OFF. |
| **high** | **Undefined Back-button behavior on Passcode Lock Screen** | `EXPERIENCE.md` does not specify what Android Back does on `Passcode Lock Screen`. On cold start it should exit/minimize the app; on warm-resume (if pushed over `Calendar / Notes` or `Nutrition`), Back **must not** pop the lock screen to reveal data. **Fix:** Explicitly specify Back = minimize/exit app on Passcode Lock Screen. |
| **medium** | **`BottomNavigationView` visibility on Passcode Lock Screen** | `EXPERIENCE.md` (L23) calls the 3-tab Bottom Navigation Bar *"persistent"*, without explicitly excluding `Passcode Lock Screen`. **Fix:** State that `BottomNavigationView` (and top app bar actions) are hidden on `Passcode Lock Screen`. |
| **medium** | **Single-device vs. `Profile Selector` ambiguity** | `EXPERIENCE.md` (L15) defines MyNotes as *"single-device"*, yet L27 retains *"Profile Selector"* on `Passcode Lock Screen`. Meanwhile, bypassing login on first launch removes `ProfileSetupFragment` (which currently creates the local profile). **Fix:** Clarify whether `Profile Selector` is removed for single-device MVP and how the implicit local profile is initialized on first launch. |
| **low** | **Warm-launch lock conflicts with system file pickers** | `EXPERIENCE.md` (L27, L97) requires PIN on *"cold/warm app launch"*. In Android, launching `OpenDocument` / `CreateDocument` for `Import Historical Data` or `Backup / Restore` backgrounds the Activity and triggers `onStart()` on return. **Fix:** Clarify warm-resume grace period or exempt in-flight `ActivityResultLauncher` pickers from re-locking. |
