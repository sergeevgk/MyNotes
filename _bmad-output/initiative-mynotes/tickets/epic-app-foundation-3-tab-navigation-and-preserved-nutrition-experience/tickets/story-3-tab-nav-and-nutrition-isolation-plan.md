---
ticket: 2
status: done
type: feature
baseline_revision: 84c53f21f0d7b39476a3b4c5d8b4675efcc1d6c2
---

# Story 2.2: 3-Tab Bottom Navigation Architecture & Preserved Nutrition Isolation

Status: done

<!-- Note: Validation is optional. Run validate-create-story for quality check before dev-story. -->

## Story

As a MyNotes user,
I want a persistent 3-tab bottom navigation bar separating Calendar/Notes, Nutrition, and Settings & Data,
so that I can switch cleanly between journaling and full nutrition tracking without losing my place or breaking existing food-tracking features.

## Acceptance Criteria

1. **Given** the user is inside the authenticated app
   **When** the user views `MainActivity`
   **Then** an `80dp` `BottomNavigationView` displays `Calendar / Notes` (`calendarFragment`), `Nutrition` (`dashboardFragment`), and `Settings & Data` (`settingsFragment`) with `{colors.period-predicted}` (`@color/period_predicted`) active indicator and `{colors.period-confirmed}` (`@color/period_confirmed`) active icon, and preserves scroll/date state when switching tabs.
2. **And** `MainActivity` hides the `BottomNavigationView` (and its `1dp` top hairline divider) on `passcodeAuthFragment`, `profileSetupFragment`, `recipeListFragment`, and `recipeBuilderFragment`.
3. **And** `Calendar / Notes` (`calendarFragment`) is the default landing tab after startup/auth (`PasscodeAuthFragment` and `ProfileSetupFragment` route to `calendarFragment` instead of `dashboardFragment`).
4. **And** all existing Nutrition flows (food logging, `< 50ms` FTS5 search, custom foods, recipes, `+250ml` water quick-log, swipe-to-delete with Undo, and CSV/TXT export) function identically with zero regression, and the Nutrition week-strip announces active date selection changes to TalkBack.

## Tasks / Subtasks

- [x] Task 1: Create `CalendarFragment` landing shell for the `Calendar / Notes` tab (AC: #1, #3)
  - [x] Create `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarFragment.kt` using View Binding (`_binding = null` in `onDestroyView()`).
  - [x] Create `app/src/main/res/layout/fragment_calendar.xml` using warm MyNotes tokens (`@color/surface_base`, `@color/ink_primary`, `@color/ink_secondary`) and calm empty-state microcopy (`"Tap any day to add a note or log your cycle."` вЂ” no Nutrition Bio-Green/Water-Blue tokens, no streak badges, no ads).
  - [x] Add `calendarFragment` title and placeholder string resources to `app/src/main/res/values/strings.xml`.
- [x] Task 2: Create Bottom Navigation resources, icons, color selectors, and menu (AC: #1)
  - [x] Create `24dp` Material vector drawables in `app/src/main/res/drawable/`:
    - `ic_nav_calendar.xml` (Calendar / Notes tab)
    - `ic_nav_nutrition.xml` (Nutrition tab)
    - `ic_nav_settings.xml` (Settings & Data tab)
  - [x] Create `app/src/main/res/color/bottom_nav_icon_tint.xml` (`state_checked="true"` -> `@color/period_confirmed`, default -> `@color/ink_secondary`).
  - [x] Create `app/src/main/res/color/bottom_nav_text_color.xml` (`state_checked="true"` -> `@color/ink_primary`, default -> `@color/ink_secondary`).
  - [x] Add `Widget.MyNotes.BottomNav.ActiveIndicator` in `app/src/main/res/values/themes.xml` (`parent="Widget.Material3.BottomNavigationView.ActiveIndicator"`, `android:color="@color/period_predicted"`).
  - [x] Create `app/src/main/res/menu/menu_bottom_nav.xml` with 3 items whose IDs match `nav_graph.xml` destinations exactly (`@id/calendarFragment`, `@id/dashboardFragment`, `@id/settingsFragment`) so `NavigationUI.setupWithNavController` preserves per-tab back stacks and scroll/date state automatically.
- [x] Task 3: Update `nav_graph.xml` and auth routing to land on `calendarFragment` (AC: #1, #3)
  - [x] In `app/src/main/res/navigation/nav_graph.xml`:
    - Keep `app:startDestination="@id/passcodeAuthFragment"` (`AD-13`).
    - Add `<fragment android:id="@+id/calendarFragment" ... />`.
    - Replace `action_passcodeAuthFragment_to_dashboardFragment` with `action_passcodeAuthFragment_to_calendarFragment` (`app:destination="@id/calendarFragment"`, `app:popUpTo="@id/passcodeAuthFragment"`, `app:popUpToInclusive="true"`).
    - Replace `action_profileSetupFragment_to_dashboardFragment` with `action_profileSetupFragment_to_calendarFragment` (`app:destination="@id/calendarFragment"`, `app:popUpTo="@id/passcodeAuthFragment"`, `app:popUpToInclusive="true"`).
    - Update `action_dashboardFragment_to_passcodeAuthFragment` and `action_settingsFragment_to_passcodeAuthFragment` to `app:popUpTo="@id/nav_graph"` and `app:popUpToInclusive="true"` so logout clears all tab back stacks cleanly.
    - Remove obsolete `action_dashboardFragment_to_settingsFragment` (Settings is now a top-level Bottom Nav tab).
  - [x] Update `PasscodeAuthFragment.kt` (lines 78 & 170) to navigate to `R.id.action_passcodeAuthFragment_to_calendarFragment`.
  - [x] Update `ProfileSetupFragment.kt` (line 96) to navigate to `R.id.action_profileSetupFragment_to_calendarFragment`.
- [x] Task 4: Wire `80dp` `BottomNavigationView` and destination visibility gate in `MainActivity` (AC: #1, #2)
  - [x] Update `app/src/main/res/layout/content_main.xml`:
    - Add `1dp` top hairline divider (`@+id/bottom_nav_divider`, `@color/border_hairline`) above `BottomNavigationView` (`@+id/bottom_nav`, `80dp` height, `@color/surface_raised`, `app:elevation="3dp"`, `app:labelVisibilityMode="labeled"`, `app:menu="@menu/menu_bottom_nav"`, `app:itemIconTint="@color/bottom_nav_icon_tint"`, `app:itemTextColor="@color/bottom_nav_text_color"`, `app:itemActiveIndicatorStyle="@style/Widget.MyNotes.BottomNav.ActiveIndicator"`).
    - Constrain `nav_host_fragment_content_main` `app:layout_constraintBottom_toTopOf="@id/bottom_nav_divider"` so fragment content is never occluded by the `80dp` bar, and expands to full height when `bottom_nav` is `View.GONE`.
    - Prevent double bottom-inset padding on `BottomNavigationView` (since `binding.main` already applies `systemBars.bottom` padding in `MainActivity`).
  - [x] Update `app/src/main/java/com/example/myfoodtracker/MainActivity.kt`:
    - Update `AppBarConfiguration` top-level set to `setOf(R.id.passcodeAuthFragment, R.id.calendarFragment, R.id.dashboardFragment, R.id.settingsFragment)`.
    - Call `binding.contentMain.bottomNav.setupWithNavController(navController)` (or via `viewBinding` ID on `<include>`).
    - Add `navController.addOnDestinationChangedListener` using a dedicated helper (e.g., `NavigationConfig.shouldShowBottomNav(destination.id)`) to hide `bottomNav` and `bottomNavDivider` (`View.GONE`) on `passcodeAuthFragment`, `profileSetupFragment`, `recipeListFragment`, `recipeBuilderFragment`, and show them (`View.VISIBLE`) on `calendarFragment`, `dashboardFragment`, and `settingsFragment`.
    - Remove the obsolete `action_settings` toolbar overflow menu handling (`onCreateOptionsMenu` / `onOptionsItemSelected` / `openSettings()`) from `MainActivity.kt` (and `menu_main.xml` if unused) since Settings is now a persistent Bottom Nav tab.
- [x] Task 5: Add TalkBack active-date announcement in `DashboardFragment` & verify Nutrition isolation (AC: #4)
  - [x] In `app/src/main/java/com/example/myfoodtracker/presentation/ui/dashboard/DashboardFragment.kt`:
    - Track `private var lastObservedDate: LocalDate? = null` (reset to `null` in `onDestroyView()`).
    - In `observeViewModel()`, when `state.activeDate != lastObservedDate`: if `lastObservedDate != null`, announce the newly selected date via `binding.rvWeekDays.announceForAccessibility(getString(R.string.a11y_date_selected, state.formattedDateHeader))` (covering week-strip taps, prev/next week buttons, Today button, and calendar picker); update `lastObservedDate = state.activeDate`.
    - Add `<string name="a11y_date_selected">Selected %1$s</string>` in `app/src/main/res/values/strings.xml`.
  - [x] Verify zero modifications to Nutrition DAOs, entities, UseCases, `FoodCatalogDatabase`, or Nutrition Bio-Green/Water-Blue styling.
- [x] Task 6: Add unit & instrumented tests and run build verification (AC: #1, #2, #3, #4)
  - [x] Add JVM unit tests in `app/src/test/java/com/example/myfoodtracker/presentation/navigation/BottomNavVisibilityTest.kt` verifying `shouldShowBottomNav(destinationId)` returns `false` for `passcodeAuthFragment`, `profileSetupFragment`, `recipeListFragment`, `recipeBuilderFragment` and `true` for `calendarFragment`, `dashboardFragment`, `settingsFragment`.
  - [x] Add instrumented navigation test in `app/src/androidTest/java/com/example/myfoodtracker/presentation/MainActivityBottomNavTest.kt` verifying `bottomNav` visibility across destinations and tab switching (compiled via `assembleDebugAndroidTest`; document for manual on-device execution per No-Emulator Policy).
  - [x] Run `.\gradlew.bat compileDebugSources`, `.\gradlew.bat testDebugUnitTest`, `.\gradlew.bat assembleDebug`, and `.\gradlew.bat assembleDebugAndroidTest`.

### Review Findings

- [x] [Review][Patch] Fix bottom-nav back-stack & state preservation when `passcodeAuthFragment` start destination is popped [`app/src/main/java/com/example/myfoodtracker/MainActivity.kt:48`]
- [x] [Review][Patch] Pop `nav_graph` inclusively on `action_profileSetupFragment_to_calendarFragment` so first-run profile setup does not remain on back stack [`app/src/main/res/navigation/nav_graph.xml:27`]
- [x] [Review][Patch] Add session guard in `CalendarFragment` to redirect to `passcodeAuthFragment` when `activeProfile == null` after OS process death [`app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarFragment.kt:20`]
- [x] [Review][Patch] Expand `MainActivityBottomNavTest` to exercise `BottomNavigationView` tab switching, verify `bottom_nav_divider` and all hidden destinations, and seed an active profile for `dashboardFragment` [`app/src/androidTest/java/com/example/myfoodtracker/presentation/MainActivityBottomNavTest.kt:17`]
- [x] [Review][Patch] Switch `BottomNavVisibility.shouldShowBottomNav` to an explicit allowlist and tighten `BottomNavVisibilityTest` assertions [`app/src/main/java/com/example/myfoodtracker/presentation/navigation/BottomNavVisibility.kt:10`]
- [x] [Review][Patch] Use `layout_height="wrap_content"` with `minHeight="80dp"` on `BottomNavigationView` to prevent clipped labels under enlarged accessibility font scales [`app/src/main/res/layout/content_main.xml:27`]
- [x] [Review][Patch] Remove orphaned `menu_main.xml` and unused `action_settings` string resource [`app/src/main/res/menu/menu_main.xml:1`]
- [x] [Review][Patch] Use `app:backgroundTint="@color/surface_raised"` on `BottomNavigationView` and remove redundant no-op inset listener in `MainActivity.kt` [`app/src/main/res/layout/content_main.xml:29`]
- [x] [Review][Defer] Align `settingsFragment` ActionBar label (`Settings` vs `Settings & Data`) and deduplicate `calendar_title` [`app/src/main/res/navigation/nav_graph.xml:56`] вЂ” deferred, pre-existing
- [x] [Review][Defer] Consolidate pre-existing `fitsSystemWindows` and IME window-inset handling in `activity_main.xml` / `MainActivity.kt` [`app/src/main/res/layout/activity_main.xml:7`] вЂ” deferred, pre-existing

## Dev Notes

### Why This Story Exists (Root Cause & Goals)
- Currently `MainActivity.kt` has no `BottomNavigationView`, `nav_graph.xml` routes `PasscodeAuthFragment` / `ProfileSetupFragment` directly to `dashboardFragment` (Nutrition), and `SettingsFragment` is only reachable from a toolbar overflow menu (`R.id.action_settings`) on `dashboardFragment`.
- Story 2.2 establishes the 3-tab MyNotes information architecture (`Calendar / Notes`, `Nutrition`, `Settings & Data`) with `Calendar / Notes` as the default landing tab, while keeping all existing Nutrition features (`DashboardFragment`, FTS5 search, recipes, water quick-log, swipe-to-delete, CSV/TXT export) completely isolated and regression-free.
- It also closes deferred action item `2.1-D3` (`sprint-status.yaml`) by adding TalkBack announcements when the active date changes in the Nutrition week-strip.

### Architecture Compliance & Guardrails
- **AD-13 (Auth Gate & 3-Tab `BottomNavigationView`):**
  - `passcodeAuthFragment` MUST remain `nav_graph` `startDestination` and route to `calendarFragment` when unlocked. (Story 2.3 will later make Passcode Lock optional and auto-route when disabled.)
  - `AppBarConfiguration` MUST mark `{passcodeAuthFragment, calendarFragment, dashboardFragment, settingsFragment}` as top-level destinations so no Up arrow appears on any of the 3 tabs or auth screen.
  - `BottomNavigationView` MUST be hidden (`View.GONE`) on `passcodeAuthFragment`, `profileSetupFragment`, `recipeListFragment`, and `recipeBuilderFragment`.
- **AD-10 (Dual-Domain Isolation):**
  - Do NOT modify Nutrition DAOs (`MealDao`, `WaterLogDao`, `RecipeDao`, `FoodCatalogDao`), Nutrition entities, or Nutrition ViewModels (`DashboardViewModel`, `FoodSearchViewModel`, `RecipeViewModel`, `RecipeBuilderViewModel`).
  - Keep Nutrition Bio-Green (`#1B4D3E`) and Water Blue (`#0288D1`) tokens strictly inside Nutrition views; `CalendarFragment` and `BottomNavigationView` use warm MyNotes tokens (`surface_base`, `surface_raised`, `border_hairline`, `period_predicted`, `period_confirmed`, `ink_primary`, `ink_secondary`).
- **AD-5 (Fragment View Binding Lifecycle Safety):**
  - `CalendarFragment` MUST nullify `_binding = null` in `onDestroyView()`.
  - `DashboardFragment` MUST reset `lastObservedDate = null` in `onDestroyView()` so returning to the Nutrition tab does not spuriously announce the already-selected date.

### Existing Files to Touch (Current State & Required Changes)
1. `app/src/main/res/navigation/nav_graph.xml` (**UPDATE**):
   - Current state: `startDestination="@id/passcodeAuthFragment"`, routes auth/profile-setup to `dashboardFragment`, has `action_dashboardFragment_to_settingsFragment`, and `action_settingsFragment_to_passcodeAuthFragment` pops to `dashboardFragment`.
   - Changes: Add `calendarFragment`, route `passcodeAuthFragment` and `profileSetupFragment` to `calendarFragment`, remove `action_dashboardFragment_to_settingsFragment`, and update logout actions (`action_dashboardFragment_to_passcodeAuthFragment`, `action_settingsFragment_to_passcodeAuthFragment`) to `popUpTo="@id/nav_graph"` `popUpToInclusive="true"`.
2. `app/src/main/java/com/example/myfoodtracker/presentation/ui/auth/PasscodeAuthFragment.kt` (**UPDATE**):
   - Current state: Lines 78 (`btnContinueAs`) and 170 (`Authenticated`) navigate to `R.id.action_passcodeAuthFragment_to_dashboardFragment`.
   - Change: Both MUST navigate to `R.id.action_passcodeAuthFragment_to_calendarFragment`. Preserve lockout timer, profile dropdown, and `RestoredSession` behavior untouched (Story 2.3 owns optional passcode refactor).
3. `app/src/main/java/com/example/myfoodtracker/presentation/ui/auth/ProfileSetupFragment.kt` (**UPDATE**):
   - Current state: Line 96 (`Success`) navigates to `R.id.action_profileSetupFragment_to_dashboardFragment`.
   - Change: Navigate to `R.id.action_profileSetupFragment_to_calendarFragment`.
4. `app/src/main/res/layout/content_main.xml` & `app/src/main/res/layout/activity_main.xml` (**UPDATE**):
   - Current state: `content_main.xml` is a `ConstraintLayout` containing only `FragmentContainerView` (`nav_host_fragment_content_main`) constrained to `parent` bottom. `activity_main.xml` includes `<include layout="@layout/content_main" />` without an `android:id`.
   - Change: Give `<include android:id="@+id/content_main" layout="@layout/content_main" />` an ID in `activity_main.xml` (so `binding.contentMain.bottomNav` is accessible via View Binding), and in `content_main.xml` add `bottom_nav_divider` (`1dp`, `@color/border_hairline`) and `bottom_nav` (`80dp`, `@color/surface_raised`, `menu_bottom_nav`) at the bottom, constraining `nav_host_fragment_content_main` `app:layout_constraintBottom_toTopOf="@id/bottom_nav_divider"`.
   - **Edge-to-edge inset note:** `MainActivity.kt` lines 30-34 already apply `systemBars.bottom` padding to `binding.main`. Ensure `BottomNavigationView` does not add duplicate bottom inset padding (e.g., `ViewCompat.setOnApplyWindowInsetsListener(bottomNav) { _, insets -> insets }` or `app:paddingBottomSystemWindowInsets="false"`).
5. `app/src/main/java/com/example/myfoodtracker/MainActivity.kt` (**UPDATE**):
   - Current state: Sets `appBarConfiguration` to `{passcodeAuthFragment, dashboardFragment}` and inflates `menu_main.xml` for `action_settings`.
   - Change: Update `appBarConfiguration`, call `setupWithNavController` on `bottomNav`, add `addOnDestinationChangedListener` to toggle `bottomNav` + `bottomNavDivider` visibility, and remove obsolete `action_settings` menu wiring.
6. `app/src/main/java/com/example/myfoodtracker/presentation/ui/dashboard/DashboardFragment.kt` (**UPDATE**):
   - Current state: Lines 233-238 update `tvActiveDateHeader` and `weekDayAdapter.submitList(state.weekDays)` without announcing date changes to TalkBack.
   - Change: Add `lastObservedDate` check in `observeViewModel()` to announce active date changes via `announceForAccessibility`, and reset `lastObservedDate = null` in `onDestroyView()`. Preserve all other Dashboard behavior intact.
7. `app/src/main/res/values/themes.xml` & `app/src/main/res/values/strings.xml` (**UPDATE**):
   - Add `Widget.MyNotes.BottomNav.ActiveIndicator` (`@color/period_predicted`) and new nav/calendar/a11y strings.

### New Files to Create
1. `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarFragment.kt`
2. `app/src/main/java/com/example/myfoodtracker/presentation/navigation/BottomNavVisibility.kt` (pure-Kotlin destination visibility helper for clean unit testing)
3. `app/src/main/res/layout/fragment_calendar.xml`
4. `app/src/main/res/menu/menu_bottom_nav.xml`
5. `app/src/main/res/color/bottom_nav_icon_tint.xml`
6. `app/src/main/res/color/bottom_nav_text_color.xml`
7. `app/src/main/res/drawable/ic_nav_calendar.xml`
8. `app/src/main/res/drawable/ic_nav_nutrition.xml`
9. `app/src/main/res/drawable/ic_nav_settings.xml`
10. `app/src/test/java/com/example/myfoodtracker/presentation/navigation/BottomNavVisibilityTest.kt`
11. `app/src/androidTest/java/com/example/myfoodtracker/presentation/MainActivityBottomNavTest.kt`

### Scope Boundaries & Do-Not-Touch Rules
- Do **NOT** implement the 7-column Month Calendar Grid, Period Pill Bars, Category Status Dots, or `DailyEntryBottomSheet` in this story (those belong to Epic 3). `CalendarFragment` is a clean, warm-themed landing shell in Story 2.2.
- Do **NOT** refactor `PasscodeAuthFragment` to be optional or remove `ProfileSetupFragment` in this story (that belongs to Story 2.3).
- Do **NOT** modify `AppDatabase`, `FoodCatalogDatabase`, or any `data/` entity/DAO/repository.
- Do **NOT** modify `DashboardViewModel` or Nutrition meal/water/recipe/search logic.

### Previous Story Intelligence (from Story 2.1)
- Warm MyNotes color tokens (`surface_base`, `surface_raised`, `border_hairline`, `period_predicted`, `period_confirmed`, `ink_primary`, `ink_secondary`) are already defined in both `res/values/colors.xml` and `res/values-night/colors.xml` вЂ” reuse them directly without duplicating hex values.
- `testDebugUnitTest` currently has 434 passing tests; all 434+ tests must continue passing.
- `androidTest` files must compile cleanly under `assembleDebugAndroidTest`, and manual on-device testing must be noted in Completion Notes per the No-Emulator Policy.

### Testing & Verification Standards
- **Automated Verification:**
  - Run `.\gradlew.bat compileDebugSources`
  - Run `.\gradlew.bat testDebugUnitTest`
  - Run `.\gradlew.bat assembleDebug` and `.\gradlew.bat assembleDebugAndroidTest`
- **No Emulator Policy:**
  - Do NOT launch or run the Android emulator. Document `MainActivityBottomNavTest` and manual UI/TalkBack verification steps (tab switching state preservation, 80dp bottom bar styling, hidden bottom bar on auth/recipe screens, TalkBack week-strip announcement) in Completion Notes for developer on-device verification.

### Project Structure Notes
- `CalendarFragment` belongs in `com.example.myfoodtracker.presentation.ui.calendar`.
- `BottomNavVisibility` belongs in `com.example.myfoodtracker.presentation.navigation`.
- Resource naming follows `fragment_calendar.xml`, `menu_bottom_nav.xml`, `ic_nav_*.xml`, `bottom_nav_*.xml`.

### References
- [Source: `_bmad-output/initiative-mynotes/archive-v6/epics.md#Story 2.2: 3-Tab Bottom Navigation Architecture & Preserved Nutrition Isolation`]
- [Source: `_bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md#AD-5, AD-10, AD-13`]
- [Source: `_bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md#1. Bottom Navigation Bar`]
- [Source: `_bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md#Information Architecture, Accessibility Floor`]
- [Source: `_bmad-output/initiative-mynotes/archive-v6/sprint-status.yaml#action_items`]
- [Source: `app/src/main/java/com/example/myfoodtracker/MainActivity.kt`]
- [Source: `app/src/main/res/navigation/nav_graph.xml`]
- [Source: `app/src/main/java/com/example/myfoodtracker/presentation/ui/dashboard/DashboardFragment.kt`]

## Dev Agent Record

### Agent Model Used

Gemini 4 Hydrogen (Medium)

### Debug Log References

- `.\gradlew.bat compileDebugSources testDebugUnitTest assembleDebug assembleDebugAndroidTest`: BUILD SUCCESSFUL in 23s; `tests=444 failures=0 errors=0 skipped=0`.

### Completion Notes List

- Created `CalendarFragment` (`fragment_calendar.xml`) as the warm-themed default landing shell for the `Calendar / Notes` tab using View Binding (`_binding = null` in `onDestroyView()`).
- Added 3-tab `BottomNavigationView` (`80dp`, `@color/surface_raised`, `1dp` `@color/border_hairline` divider, `@color/period_predicted` active pill indicator, `@color/period_confirmed` active icon, `@color/ink_primary` active label) in `content_main.xml` with `menu_bottom_nav.xml` and `NavigationUI.setupWithNavController` for automatic per-tab back stack and state preservation.
- Added `BottomNavVisibility` helper and wired `MainActivity` `addOnDestinationChangedListener` to hide `BottomNavigationView` and its divider on `passcodeAuthFragment`, `profileSetupFragment`, `recipeListFragment`, and `recipeBuilderFragment`, and updated `AppBarConfiguration` to mark `passcodeAuthFragment`, `calendarFragment`, `dashboardFragment`, and `settingsFragment` as top-level destinations.
- Updated `nav_graph.xml`, `PasscodeAuthFragment.kt`, and `ProfileSetupFragment.kt` so post-auth/setup routes to `calendarFragment` (`Calendar / Notes` landing tab), and updated logout actions to pop `nav_graph` inclusive.
- Added TalkBack active-date change announcements (`a11y_date_selected`) in `DashboardFragment.kt` without altering Nutrition DAOs, entities, ViewModels, or Bio-Green/Water-Blue styling.
- Added JVM unit tests (`BottomNavVisibilityTest.kt`) and Android instrumented navigation test (`MainActivityBottomNavTest.kt`).
- **Manual Testing Notice (No-Emulator Policy):** `MainActivityBottomNavTest` and manual UI/TalkBack verification (80dp bottom bar appearance, tab switching state preservation across `Calendar / Notes` / `Nutrition` / `Settings & Data`, hidden bottom bar on auth/recipe screens, and TalkBack week-strip active date announcement) were compiled (`assembleDebug`, `assembleDebugAndroidTest`) but not executed on an emulator per project policy; please run `connectedDebugAndroidTest` and verify on a physical Android device.

### File List

- `app/src/main/java/com/example/myfoodtracker/MainActivity.kt`
- `app/src/main/java/com/example/myfoodtracker/presentation/navigation/BottomNavVisibility.kt`
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/auth/PasscodeAuthFragment.kt`
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/auth/ProfileSetupFragment.kt`
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/calendar/CalendarFragment.kt`
- `app/src/main/java/com/example/myfoodtracker/presentation/ui/dashboard/DashboardFragment.kt`
- `app/src/main/res/color/bottom_nav_icon_tint.xml`
- `app/src/main/res/color/bottom_nav_text_color.xml`
- `app/src/main/res/drawable/ic_nav_calendar.xml`
- `app/src/main/res/drawable/ic_nav_nutrition.xml`
- `app/src/main/res/drawable/ic_nav_settings.xml`
- `app/src/main/res/layout/activity_main.xml`
- `app/src/main/res/layout/content_main.xml`
- `app/src/main/res/layout/fragment_calendar.xml`
- `app/src/main/res/menu/menu_bottom_nav.xml`
- `app/src/main/res/navigation/nav_graph.xml`
- `app/src/main/res/values/strings.xml`
- `app/src/main/res/values/themes.xml`
- `app/src/test/java/com/example/myfoodtracker/presentation/navigation/BottomNavVisibilityTest.kt`
- `app/src/androidTest/java/com/example/myfoodtracker/presentation/MainActivityBottomNavTest.kt`
- `_bmad-output/implementation-artifacts/2-2-3-tab-bottom-navigation-architecture-and-preserved-nutrition-isolation.md`
- `_bmad-output/initiative-mynotes/archive-v6/sprint-status.yaml`

### Change Log

- 2026-11-16: Implemented Story 2.2 (3-tab `BottomNavigationView` architecture with `CalendarFragment` landing tab, destination visibility gate, updated auth/setup routing, TalkBack active-date announcement in `DashboardFragment`, and unit/instrumented navigation tests).
