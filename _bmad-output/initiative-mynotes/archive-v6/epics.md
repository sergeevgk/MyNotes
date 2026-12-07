---
stepsCompleted:
  - step-01-validate-prerequisites
  - step-02-design-epics
  - step-03-create-stories
  - step-04-final-validation
inputDocuments:
  - _bmad-output/planning-artifacts/prds/prd-MyFoodTracker-2026-10-31/prd.md
  - _bmad-output/planning-artifacts/prds/prd-MyFoodTracker-2026-10-31/addendum.md
  - _bmad-output/planning-artifacts/architecture/architecture-MyFoodTracker-2026-09-06/ARCHITECTURE-SPINE.md
  - _bmad-output/planning-artifacts/ux-designs/ux-MyFoodTracker-2026-09-06/DESIGN.md
  - _bmad-output/planning-artifacts/ux-designs/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md
  - _bmad-output/planning-artifacts/DESIGN_VISION_AND_REFERENCES.md
---

# MyFoodTracker (MyNotes) - Epic Breakdown

## Overview

This document provides the complete epic and story breakdown for MyFoodTracker (transitioning to **MyNotes**), decomposing the requirements from the PRD (`2026-10-31`), Technical Addendum, UX Design contract (`DESIGN.md` & `EXPERIENCE.md`), Design Vision & References, and Architecture Spine into implementable stories, while protecting existing Nutrition/Food Tracker functionality against regression.

## Requirements Inventory

### Functional Requirements

- **FR-1: Default Month Calendar Display**: Render a standard 7-column (Monday or Sunday start per device locale) monthly calendar grid upon startup (after optional authentication), with today highlighted and horizontal swipe or previous/next chevron month pagination.
- **FR-2: Continuous Multi-Day Period Pill Bars**: Render period spans across the calendar grid as continuous horizontal pill bars with rounded outer endpoints: solid crimson for confirmed past periods (breaking cleanly at week boundaries and continuing on the next row) and a visually distinct dashed border / 30% opacity pastel fill for projected future periods.
- **FR-3: Category Status Dots**: Render up to 3 compact category status dots beneath the day numeral when notes or check-ins exist for that date (green for energy/sleep/wellness, purple/blue for mood, amber/orange for physical symptoms, neutral for freeform-only text).
- **FR-4: Daily Sheet Invocation & Persistence**: Tapping any date cell opens the Unified Daily Entry Sheet populated with existing records for that date, displaying the formatted target date header, and committing changes to Room DB within 100ms on dismissal or Save.
- **FR-5: Instant Period Toggle & Flow Intensity Selector**: Provide an instant "Period active today" toggle at the top of the Daily Entry Sheet that reveals a 4-state flow intensity selector (`Spotting`, `Light`, `Medium` [default], `Heavy`); toggling off removes period active status for that day.
- **FR-6: Structured Quick Check-in Chips**: Provide single-tap toggleable chip sets for Mood (`Pleasant`, `Neutral`, `Unpleasant`), Energy & Sleep (`Well-rested`, `Tired`, `High energy`, `Low energy`), and multi-select Physical Symptoms (`Cramps`, `Headache`, `Bloating`, `Backache`, `Tender breasts`).
- **FR-7: Freeform Journal Text Area**: Provide an expandable, distraction-free multi-line plain-text editor within the Daily Entry Sheet without character limits, auto-saving content without requiring separate submission.
- **FR-8: Cold-Start Baseline Configuration**: Provide user-configurable baseline cycle length (default 28 days, valid 18–60d) and period duration (default 5 days, valid 1–15d) in Settings for projecting future periods when fewer than 3 completed cycles are logged.
- **FR-9: Rolling Average Adaptive Prediction**: Compute projected cycle start dates using a rolling average of the last $N$ completed cycles ($3 \le N \le 6$) once $\ge 3$ completed cycles exist, and predict bleeding duration as the rounded mean bleeding length of those $N$ cycles.
- **FR-10: Anomaly Filtering**: Tag any historical cycle interval `< 18` days or `> 60` days as an anomaly and exclude it from rolling average calculations unless the user explicitly toggles "Include in predictions" in Settings.
- **FR-11: Flat Format Historical Data Import**: Parse and import structured historical records from local UTF-8 CSV or JSON files (`date`, `record_type`, optional `flow_intensity`, `symptoms`, `note`), reconstruct contiguous period spans and daily notes atomically, and show a summary preview dialog (plus conflict resolution or line-numbered error feedback) before committing.
- **FR-12: Full Offline Backup and Export**: Export and restore the unified Room database (encompassing notes, cycles, profiles, and food tracking) to user-selected local storage via Android SAF, creating a timestamped local backup and restoring cleanly without orphaned relationships.
- **FR-13: Top-Level Navigation Architecture**: Provide a persistent 3-tab Bottom Navigation Bar with `Calendar / Notes` (default landing view), `Nutrition` (preserved Food Tracker module), and `Settings & Data`, preserving scroll and active state across tab switches.
- **FR-14: Nutrition Module Isolation & Regression Protection**: Preserve existing food logging, FTS5 food catalog search (`< 50ms`), custom food creation, reusable recipes, weekly/monthly nutrition navigation, water `+250ml` quick-logging, and CSV/TXT export views, ViewModels, and database tables (`MealEntity`, `FoodItemEntity`, `WaterLogEntity`, etc.) with zero feature regression.
- **FR-15: Optional Passcode Lock & Implicit Local Profile**: Passcode Lock is OFF by default, auto-loading an implicit single local profile directly to `Calendar / Notes`. When enabled in Settings (requiring Set + Confirm 4-digit PIN to enable and current PIN verification to disable), prompt for 4-digit PIN on cold start and warm-resume (exempting in-flight SAF file pickers).

### NonFunctional Requirements

- **NFR-1: Data Privacy & Local Sovereignty**: All journal entries, period records, health notes, and nutrition logs are stored strictly in the local Room database; zero network requests, analytics SDKs, or telemetry.
- **NFR-2: Performance & Frame Rate**: Month Calendar View renders cells, pill bars, and status dots smoothly at 60fps; date cell tap-to-sheet latency `<= 100ms`; FTS5 food autocomplete `< 50ms`.
- **NFR-3: Aesthetic & Ergonomic Simplicity**: Visual styling adheres to soft, warm tones with muted greens and understated rose accents; high-contrast neon colors, dense decoration, streak gamification, and unsolicited medical advice are forbidden.
- **NFR-4: Database Integrity**: Non-destructive Room schema migration from existing v4 to v5+ preserving all existing food, recipe, water, and profile records.

### Additional Requirements

- **Clean Architecture & Package Boundaries (AD-1, AD-3, AD-4)**: Enforce `domain/` (pure Kotlin, zero Android/Room imports, single-purpose UseCases with `operator fun invoke()`), `data/` (Room entities/DAOs, private entity-to-domain mappers, repositories), and `presentation/` (Fragments, ViewModels, View Binding).
- **Synchronous Room DB Access & Async Heavy Import (AD-2, AD-12)**: Keep `.allowMainThreadQueries()` on `AppDatabase` for instant local queries and reactive `LiveData` DAOs; execute heavy CSV/JSON import parsing off the main thread (`Dispatchers.IO`) and commit in a single atomic Room `@Transaction` with date-level merge (`YYYY-MM-DD`).
- **Unified `AppDatabase` & Explicit Migrations (AD-9)**: Place `daily_entries` and `period_logs` in unified `AppDatabase` (`version = 5+`, `exportSchema = true`). Capture `AppDatabase/4.json` baseline, remove `fallbackToDestructiveMigration()` from `AppModule.kt`, provide explicit `Migration(4, 5)`, serialize `DailyEntryEntity.symptoms` via `@TypeConverter` (`org.json.JSONArray`), and update `BackupDatabaseUseCase` (`EXPECTED_USER_VERSION`, `REQUIRED_TABLES`) in lockstep. Keep `FoodCatalogDatabase` separate with `BundledSQLiteDriver` (AD-8).
- **Single Cycle Prediction UseCase & `CyclePreferencesStore` (AD-11)**: Centralize `PeriodSpan` reconstruction (`gap <= 1` day), anomaly filtering, and rolling-average math in a single `domain/usecase/` UseCase. Store cycle baseline and per-cycle anomaly overrides in `CyclePreferencesStore` (`SharedPreferences`), pruning stale overrides after DB restore.
- **Auth Gate & 3-Tab `BottomNavigationView` (AD-13)**: Keep `passcodeAuthFragment` as `nav_graph` `startDestination` routing to `calendarFragment` when unlocked/disabled; hide `BottomNavigationView` on auth, setup, and detail destinations (`passcodeAuthFragment`, `profileSetupFragment`, `recipeListFragment`, `recipeBuilderFragment`).
- **Centralized Koin DI & Fragment Lifecycle Safety (AD-5, AD-6)**: Register all dependencies centrally in `AppModule.kt`; nullify `_binding = null` in `onDestroyView()` and observe `LiveData` with `viewLifecycleOwner`.
- **Testing & Build Verification**: Verify with `testDebugUnitTest` (MockK + `core-testing`), `compileDebugSources`, `assembleDebug`, and `androidTest` Room/Migration tests (`Room.inMemoryDatabaseBuilder`, `MigrationTestHelper` — manual on-device execution required per no-emulator policy).

### UX Design Requirements

- **UX-DR1: Warm Surface & Color Token System**: Implement light (`#FAF8F5` base, `#FFFFFF` raised, `#F3EFEA` subtle) and dark (`#161412` base, `#211E1B` raised, `#2B2723` subtle) surfaces, warm inks, `1dp` hairlines, crimson confirmed period (`#B8324F` / `#D9536F`), pastel predicted period (`#F2D5DC` + dashed `#C96B82`), 4 category dot tokens, `>= 4.5:1` contrast, and keep Nutrition Bio-Green (`#1B4D3E`) / Water Blue (`#0288D1`) isolated to the Nutrition tab.
- **UX-DR2: Typography & Tabular Figures (`tnum`)**: Apply Material 3 type scale (Headline Small `24sp`, Title Medium `16sp` SemiBold, Body Large `16sp` with `1.5` line height for journal canvas, Body Medium `14sp`, Label/Body Small `12sp`) with `fontFeatureSettings = "tnum"` on all macro readouts and cycle numbers, supporting up to 200% dynamic text scaling without clipping.
- **UX-DR3: Persistent 3-Tab Bottom Navigation Bar**: Render `80dp` `{colors.surface-raised}` bottom bar with `1dp` top hairline, `{colors.period-predicted}` active pill indicator, and `{colors.period-confirmed}` active icon for `Calendar / Notes`, `Nutrition`, and `Settings & Data`.
- **UX-DR4: Month Calendar Grid Component**: Render 7-column grid with `4dp` cell gutters, `8dp` outer padding, `>= 48dp` cell touch height, today indicator (`{colors.surface-subtle}` fill + `1.5dp` `{colors.ink-primary}` outline), month/year header with chevrons, and horizontal swipe pagination.
- **UX-DR5: Continuous Period Pill Bar Component**: Render `20dp`-high horizontal pill bars with `{rounded.full}` outer endpoints, `0px` inner corners, clean week-boundary breaks, solid crimson for confirmed spans, and 30% pastel + `1dp` dashed border for predicted spans.
- **UX-DR6: Category Status Dots Component**: Render centered row of `6dp` circular dots (`4dp` gap) beneath the period bar slot, capped at 3 dots per cell using deterministic priority: `Symptoms (amber) > Mood (purple/blue) > Wellness/Energy/Sleep (green) > Freeform-only (neutral)`.
- **UX-DR7: Unified Daily Entry Sheet Component**: Implement modal bottom sheet (`{rounded.lg}` top corners, max `85vh`, `{colors.surface-raised}`) with formatted date header + `Done` action, Tier 1 *"Period active today"* switch + 4-state `{rounded.sm}` flow selector, Tier 2 single-tap Mood/Energy&Sleep/Symptom chips, and Tier 3 expandable `{colors.surface-subtle}` plain-text journal canvas (`"Write a note for today…"`).
- **UX-DR8: Historical Import Summary Dialog & Conflict/Error States**: Implement centered M3 dialog (`{rounded.lg}`, `{spacing.5}` padding) showing file name, tabular counts, and `[Cancel]` / `[Confirm Import]`; display `{colors.danger}` inline error with exact line number on malformed rows, `"No valid records found in file."` on 0-row files, and `[Merge Non-Empty]` / `[Overwrite Existing]` prompt on date conflicts.
- **UX-DR9: Passcode Lock Screen Component**: Implement full-screen `{colors.surface-base}` lock view with 4 `12dp` PIN dots (empty/filled/error), 3x4 `>= 48dp` circular numeric keypad, Back button minimizing/exiting app without revealing data, and `"Incorrect passcode."` error state.
- **UX-DR10: Settings & Data Controls Screen**: Implement scrollable `{colors.surface-base}` list of `{colors.surface-raised}` cards (`{rounded.md}`, `1dp` hairline) housing Passcode Lock toggle (Set+Confirm PIN / Verify PIN dialogs), Cycle Length (`18–60d`) & Period Duration (`1–15d`) `tnum` inputs with inline `{colors.danger}` validation, Anomaly cycle `"Include in predictions"` toggles, SAF `Import Historical Data` & `Backup / Restore Database` (with `{colors.danger}` overwrite warning), and preserved Nutrition Goals & CSV Export.
- **UX-DR11: Accessibility, Reduce Motion & Responsive Tablet/Foldable Layouts**: Enforce `>= 48dp` touch targets, TalkBack content descriptions for calendar cells, macro header, and water widget, Reduce Motion support (skipping sheet slide/wave animations), and `>= 600dp` tablet/foldable layout constraints (`640dp` centered calendar/settings, `560dp` centered bottom sheets, `24dp` margins).
- **UX-DR12: Calm Microcopy & Anti-Pattern Guardrails**: Use calm, non-judgmental microcopy per `EXPERIENCE.md` Voice & Tone table; exclude ads, fertile-window/ovulation UI, streak counters, and guilt-inducing nudges.

### FR Coverage Map

- **FR-1:** Epic 3 — Default Month Calendar Display
- **FR-2:** Epic 3 (confirmed spans) & Epic 4 (predicted spans) — Continuous Multi-Day Period Pill Bars
- **FR-3:** Epic 3 — Category Status Dots (max 3 per cell)
- **FR-4:** Epic 3 — Daily Sheet Invocation & Persistence (`<= 100ms`)
- **FR-5:** Epic 3 — Instant Period Toggle & 4-State Flow Intensity Selector
- **FR-6:** Epic 3 — Structured Quick Check-in Chips (Mood, Energy & Sleep, Symptoms)
- **FR-7:** Epic 3 — Freeform Journal Text Area
- **FR-8:** Epic 4 — Cold-Start Baseline Configuration (`28d` / `5d` defaults)
- **FR-9:** Epic 4 — Rolling Average Adaptive Prediction (`3–6` cycles)
- **FR-10:** Epic 4 — Anomaly Filtering (`< 18d` or `> 60d`)
- **FR-11:** Epic 5 — Flat Format Historical Data Import (CSV / JSON)
- **FR-12:** Epic 5 — Full Offline Backup and Export (Unified Room DB via SAF)
- **FR-13:** Epic 2 — Top-Level 3-Tab Bottom Navigation Architecture
- **FR-14:** Epic 2 — Nutrition Module Isolation & Regression Protection
- **FR-15:** Epic 1 (auth performance) & Epic 2 (optional lock & implicit profile) — Optional Passcode Lock & Implicit Local Profile

## Epic List

### Epic 1: Authentication & Transition Performance Hardening
Eliminate main-thread PBKDF2 passcode hashing stutter during authentication and unlock navigation so transitions run smoothly at 60fps (`0ms` main-thread blocking).
**FRs covered:** FR-15 (auth performance), NFR-2

### Epic 2: App Foundation, 3-Tab Navigation & Preserved Nutrition Experience
Establish the warm MyNotes theme, non-destructive Room v5 schema migration, 3-tab Bottom Navigation Bar (`Calendar / Notes`, `Nutrition`, `Settings & Data`), optional Passcode Lock (OFF by default with implicit local profile), and regression-protected Nutrition module.
**FRs covered:** FR-13, FR-14, FR-15

### Epic 3: Month Calendar View & Daily Well-Being Journaling
Enable users to view a responsive 7-column monthly calendar with solid confirmed period pill bars and up to 3 category status dots, and tap any day (`<= 100ms`) to log period status/flow, mood/energy/sleep/symptom check-in chips, and freeform journal notes in the Unified Daily Entry Sheet.
**FRs covered:** FR-1, FR-2 (confirmed spans), FR-3, FR-4, FR-5, FR-6, FR-7

### Epic 4: Adaptive Period Prediction & Cycle Settings
Enable users to configure baseline cycle/period lengths, view projected future cycles as distinct dashed/30%-pastel pill bars, benefit from 3–6 cycle rolling-average predictions, and review or toggle flagged anomaly cycles (`< 18d` or `> 60d`) in Settings.
**FRs covered:** FR-2 (predicted spans), FR-8, FR-9, FR-10

### Epic 5: Historical Data Import & Unified Offline Backup/Restore
Enable users to import multi-year cycle and journal records from local CSV or JSON files with atomic validation, summary preview, and conflict resolution, and to export/restore unified Room database backups via Android SAF.
**FRs covered:** FR-11, FR-12

---

## Epic 1: Authentication & Transition Performance Hardening

Eliminate main-thread PBKDF2 passcode hashing stutter during authentication and unlock navigation so transitions run smoothly at 60fps (`0ms` main-thread blocking).

### Story 1.1: Offload PBKDF2 Passcode Hashing to Background Dispatcher

As a MyNotes user,
I want passcode verification and hashing to execute off the Android main UI thread,
So that unlocking the app and navigating to the main screen is instantaneous and stutter-free at 60fps.

**Acceptance Criteria:**

**Given** a user profile has a PBKDF2-hashed passcode stored locally
**When** the user submits a 4-digit PIN on `PasscodeAuthFragment` (or creates/verifies a PIN)
**Then** `PasscodeAuthViewModel` executes `AuthenticateUserUseCase` / `PasscodeHasher` on `Dispatchers.Default` (or `Dispatchers.IO`) rather than the main UI thread
**And** the main thread experiences `0ms` blocking from PBKDF2 iterations during Jetpack Navigation fragment transactions
**And** `PasscodeAuthViewModel` unit tests verify both successful unlock and invalid passcode states using coroutine test dispatchers without touching `AppDatabase` directly.

---

## Epic 2: App Foundation, 3-Tab Navigation & Preserved Nutrition Experience

Establish the warm MyNotes theme, non-destructive Room v5 schema migration, 3-tab Bottom Navigation Bar (`Calendar / Notes`, `Nutrition`, `Settings & Data`), optional Passcode Lock (OFF by default with implicit local profile), and regression-protected Nutrition module.

### Story 2.1: Non-Destructive Room Database v5 Migration & Warm MyNotes Theme

As a MyNotes user,
I want the app to upgrade to the MyNotes visual theme and database schema without losing any existing food, recipe, water, or profile records,
So that my historical nutrition data stays intact while the app adopts a calm, warm visual identity.

**Acceptance Criteria:**

**Given** an existing `AppDatabase` v4 schema with user profiles, meals, food items, recipes, and water logs
**When** the app upgrades to `AppDatabase` v5 (`exportSchema = true`)
**Then** `AppDatabase/4.json` is captured as the baseline, `fallbackToDestructiveMigration()` is removed from `AppModule.kt`, and an explicit `Migration(4, 5)` creates `daily_entries` and `period_logs` without altering or losing any existing Nutrition/Profile rows
**And** `DailyEntryEntity.symptoms` (`List<String>`) uses a Room `@TypeConverter` serializing as a JSON array string (`org.json.JSONArray`)
**And** `MigrationTestHelper` in `androidTest` verifies `Migration(4, 5)` preserves pre-existing v4 data
**And** light/dark Material 3 theme resources implement the warm `DESIGN.md` surface/ink/period/dot tokens (`>= 4.5:1` contrast) and `tnum` typography scale while keeping Nutrition Bio-Green (`#1B4D3E`) and Water Blue (`#0288D1`) tokens isolated to Nutrition screens.

### Story 2.2: 3-Tab Bottom Navigation Architecture & Preserved Nutrition Isolation

As a MyNotes user,
I want a persistent 3-tab bottom navigation bar separating Calendar/Notes, Nutrition, and Settings & Data,
So that I can switch cleanly between journaling and full nutrition tracking without losing my place or breaking existing food-tracking features.

**Acceptance Criteria:**

**Given** the user is inside the authenticated app
**When** the user views `MainActivity`
**Then** an `80dp` `BottomNavigationView` displays `Calendar / Notes`, `Nutrition` (`dashboardFragment`), and `Settings & Data` (`settingsFragment`) with `{colors.period-predicted}` active indicator and `{colors.period-confirmed}` active icon, and preserves scroll/date state when switching tabs
**And** `MainActivity` hides the `BottomNavigationView` on `passcodeAuthFragment`, `profileSetupFragment`, `recipeListFragment`, and `recipeBuilderFragment`
**And** `Calendar / Notes` is the default landing tab after startup/auth
**And** all existing Nutrition flows (food logging, `< 50ms` FTS5 search, custom foods, recipes, `+250ml` water quick-log, swipe-to-delete with Undo, and CSV/TXT export) function identically with zero regression, and the Nutrition week-strip announces active date selection changes to TalkBack.

### Story 2.3: Optional Passcode Lock & Implicit Single Local Profile

As a MyNotes user,
I want Passcode Lock to be optional (off by default) with a simple toggle in Settings to enable or disable a 4-digit PIN,
So that I can open my journal immediately without friction, or enable local PIN protection whenever I want privacy.

**Acceptance Criteria:**

**Given** Passcode Lock is OFF (default state on fresh or migrated install)
**When** the user launches the app
**Then** `PasscodeAuthFragment` (still `nav_graph` `startDestination`) auto-loads the implicit single local profile and routes directly to `Calendar / Notes` without showing a profile setup or lock screen
**When** the user toggles Passcode Lock ON in `Settings & Data`
**Then** a Set 4-digit PIN + Confirm PIN dialog/sheet validates matching 4-digit PINs (showing inline `{colors.danger}` error on mismatch without enabling lock) before enabling the lock
**When** Passcode Lock is ON
**Then** cold start and warm-resume (`onStart`) display `PasscodeAuthFragment` (4 `12dp` PIN dots, 3x4 `>= 48dp` numeric keypad, Bottom Navigation Bar & top bar hidden), **exempting** in-flight Android SAF `OpenDocument` / `CreateDocument` file pickers
**And** pressing Android Back on `PasscodeAuthFragment` exits/minimizes the app without revealing underlying screens, and an incorrect PIN highlights dots in `{colors.danger}` with `"Incorrect passcode."`
**When** the user toggles Passcode Lock OFF in `Settings & Data`
**Then** the user must verify their current 4-digit PIN before the lock is disabled.

---

## Epic 3: Month Calendar View & Daily Well-Being Journaling

Enable users to view a responsive 7-column monthly calendar with solid confirmed period pill bars and up to 3 category status dots, and tap any day (`<= 100ms`) to log period status/flow, mood/energy/sleep/symptom check-in chips, and freeform journal notes in the Unified Daily Entry Sheet.

### Story 3.1: Month Calendar Grid & Navigation

As a MyNotes user,
I want to see a calm, 7-column monthly calendar as my default landing screen and swipe or tap chevrons to browse months,
So that I can orient myself in time at a glance without clutter, streaks, or distractions.

**Acceptance Criteria:**

**Given** the user lands on the `Calendar / Notes` tab
**When** `CalendarFragment` renders
**Then** it displays a 7-column monthly grid (Monday or Sunday start per device locale) with `4dp` cell gutters, `8dp` outer padding, `>= 48dp` touch height per cell, and today highlighted with `{colors.surface-subtle}` fill and a `1.5dp` `{colors.ink-primary}` ring
**And** the month/year header displays previous/next chevron buttons and supports horizontal swipe pagination between months
**And** when no history is logged, the calendar shows clean empty cells with the calm microcopy `"Tap any day to add a note or log your cycle."` (zero streak badges, ads, or fertility prompts)
**And** on tablet/foldable screens (`>= 600dp`), the calendar grid is constrained to a centered `640dp` max-width column with `24dp` margins, and supports up to 200% system font scaling without clipping.

### Story 3.2: Confirmed Period Pill Bars & Category Status Dots on Calendar

As a MyNotes user,
I want my logged period days to appear as continuous crimson pill bars and my daily notes/check-ins to appear as up to 3 color-coded dots beneath each date,
So that I can read my cycle history and well-being patterns at a glance.

**Acceptance Criteria:**

**Given** `PeriodLogEntity` and `DailyEntryEntity` records exist in `AppDatabase`
**When** `CalendarViewModel` loads the displayed month via reactive `LiveData`
**Then** contiguous period logs (`gap <= 1` day, reconstructed by the domain UseCase) render as `20dp`-high solid `{colors.period-confirmed}` horizontal pill bars with `{rounded.full}` outer endpoints, `0px` inner corners, and clean week-boundary row breaks
**And** up to 3 `6dp` Category Status Dots (`4dp` gap) render centered beneath the period bar slot using deterministic priority: `Symptoms ({colors.dot-symptom} amber) > Mood ({colors.dot-mood} purple/blue) > Wellness/Energy/Sleep ({colors.dot-wellness} green) > Freeform-only ({colors.dot-note} neutral)`
**And** the month grid renders smoothly at `60fps` and each populated calendar cell provides a clear TalkBack description (e.g., `"Tuesday, November 3, 2026. Period active, Medium flow. Wellness and symptom notes logged."`).

### Story 3.3: Unified Daily Entry Sheet (Period Flow, Check-in Chips & Freeform Journal)

As a MyNotes user,
I want to tap any calendar date to open a single daily sheet where I can toggle my period flow, tap quick check-in chips, and write a freeform note,
So that I can complete a daily check-in in under 15 seconds with automatic local saving.

**Acceptance Criteria:**

**Given** the user is on `Calendar / Notes`
**When** the user taps any date cell
**Then** `DailyEntryBottomSheet` opens within `<= 100ms` (`{rounded.lg}` top corners, max `85vh`, centered `560dp` max-width on `>= 600dp` screens, skipping slide animation when Reduce Motion is enabled), populated with existing `PeriodLog` and `DailyEntry` data for that date and displaying the formatted date header + `Done` action
**And** Tier 1 provides *"Period active today"* switch; toggling ON reveals a 4-state `{rounded.sm}` flow selector (`Spotting`, `Light`, `Medium` [default], `Heavy`), and toggling OFF removes the period log for that date
**And** Tier 2 provides single-tap `>= 48dp` toggleable chips for Mood (`Pleasant`, `Neutral`, `Unpleasant`), Energy & Sleep (`Well-rested`, `Tired`, `High energy`, `Low energy`), and multi-select Physical Symptoms (`Cramps`, `Headache`, `Bloating`, `Backache`, `Tender breasts`)
**And** Tier 3 provides an expandable `{colors.surface-subtle}` plain-text journal canvas (`16sp`, `1.5` line height, no character limit, placeholder `"Write a note for today…"`)
**And** tapping `Done` or dismissing the sheet commits all changes atomically to Room DB in `<= 100ms` (creating no empty record if nothing was selected or entered) and immediately updates the calendar cell's pill bar and dots.

---

## Epic 4: Adaptive Period Prediction & Cycle Settings

Enable users to configure baseline cycle/period lengths, view projected future cycles as distinct dashed/30%-pastel pill bars, benefit from 3–6 cycle rolling-average predictions, and review or toggle flagged anomaly cycles (`< 18d` or `> 60d`) in Settings.

### Story 4.1: Cycle Prediction Engine & Projected Pill Bars on Calendar

As a MyNotes user,
I want the app to project my upcoming period dates on the calendar using my baseline or rolling-average cycle history,
So that I can plan ahead for travel or daily life without confusing projections with confirmed history.

**Acceptance Criteria:**

**Given** at least 1 confirmed period span is logged in `AppDatabase`
**When** the single pure-Kotlin Cycle Prediction UseCase (`AD-11`) computes upcoming cycle projections
**Then** when `< 3` completed cycles exist, it projects using the configured baseline in `CyclePreferencesStore` (default `28d` cycle length, `5d` bleeding duration)
**And** when `>= 3` completed cycles exist, it computes `PredictedStart = LastPeriodStart + round(mean(CycleLength))` and `PredictedDuration = round(mean(BleedingDuration))` over the last $N$ valid cycles ($3 \le N \le 6$), automatically excluding anomaly cycles (`< 18d` or `> 60d`) unless explicitly included
**And** `CalendarFragment` renders projected spans as `20dp`-high `{colors.period-predicted}` (30% pastel) horizontal pill bars with a `1dp` dashed `{colors.period-predicted-border}` stroke (`{rounded.full}` outer endpoints, clean week-boundary breaks) and TalkBack announcement `"Projected period day."`
**And** unit tests in `testDebugUnitTest` verify cold-start, 3–6 cycle rolling average, rounding, and `< 18d` / `> 60d` anomaly exclusion math.

### Story 4.2: Cycle Baseline & Anomaly Inclusion Controls in Settings

As a MyNotes user,
I want to customize my baseline cycle and period lengths and choose whether irregular outlier cycles are included in predictions,
So that my cycle projections stay accurate and tailored to my body without unsolicited health advice.

**Acceptance Criteria:**

**Given** the user opens `Settings & Data`
**When** the user views the Cycle & Rhythm section (`{colors.surface-raised}` card, `640dp` centered max-width on `>= 600dp` screens)
**Then** compact `tnum` numeric inputs allow editing Baseline Cycle Length (`28d` default, valid `18–60d`) and Period Duration (`5d` default, valid `1–15d`)
**And** entering an out-of-range value (`< 18` or `> 60` for cycle length; `< 1` or `> 15` for period duration) shows an inline `{colors.danger}` validation error and prevents saving
**And** when `< 3` cycles are recorded, calm microcopy displays `"Projected using your 28-day baseline. Updates after 3 cycles."`
**And** any flagged `< 18d` or `> 60d` anomaly cycles are listed with calm microcopy (`"Cycle of X days excluded from average. Include in predictions?"`) and an explicit M3 `"Include in predictions"` switch persisted in `CyclePreferencesStore`, immediately recalculating calendar predictions on toggle.

---

## Epic 5: Historical Data Import & Unified Offline Backup/Restore

Enable users to import multi-year cycle and journal records from local CSV or JSON files with atomic validation, summary preview, and conflict resolution, and to export/restore unified Room database backups via Android SAF.

### Story 5.1: Historical CSV/JSON Data Import with Atomic Validation & Conflict Resolution

As a MyNotes user,
I want to import my multi-year period and note history from a local CSV or JSON file with a clear preview and safe conflict handling,
So that I can migrate years of personal records without manual re-entry or risking partial/corrupted data.

**Acceptance Criteria:**

**Given** the user taps `Import Historical Data` in `Settings & Data`
**When** the user selects a local UTF-8 CSV or JSON file via Android SAF `OpenDocument` (exempt from warm-resume passcode lock; cancelling returns silently)
**Then** `HistoricalImportParser` parses and validates all rows off the main thread (`Dispatchers.IO`), supporting RFC 4180 CSV (`date,record_type,flow_intensity,symptoms,note`) and JSON array formats, and expanding paired `period_start -> period_end` ranges into daily `PeriodLogEntity` rows (`MEDIUM` default flow)
**And** if any row has a malformed ISO-8601 date or invalid `record_type`, or if the file has 0 valid rows or an I/O error, the import aborts with zero DB writes and displays an inline `{colors.danger}` error (e.g., `"Import stopped: invalid date format on line 42."` or `"No valid records found in file."`)
**And** when valid, the **Historical Import Summary Dialog** (`{rounded.lg}`, `{spacing.5}` padding) displays the file name, tabular counts (`"Found X cycles and Y notes (YYYY–YYYY). Import to device?"`), and `[Cancel]` / `[Confirm Import]` actions
**And** when imported dates overlap existing records, a conflict prompt offers `[Merge Non-Empty]` (append differing non-empty notes, union symptoms, keep existing non-null mood/energy/sleep and period rows) or `[Overwrite Existing]`
**And** confirming commits all changes in a single atomic Room `@Transaction` (`AD-12`), immediately updating Calendar pill bars, status dots, and rolling-average predictions.

### Story 5.2: Unified Offline Database Backup & Restore (v5 Lockstep)

As a MyNotes user,
I want to export and restore a full local backup of my unified database (notes, cycles, profiles, and food tracking),
So that all my personal records remain portable and safe across device changes without cloud servers.

**Acceptance Criteria:**

**Given** `AppDatabase` is at version 5 with `daily_entries`, `period_logs`, and all preserved Nutrition/Profile tables
**When** `BackupDatabaseUseCase` (`EXPECTED_USER_VERSION = 5`, `REQUIRED_TABLES`) is updated in lockstep with `AppDatabase` v5 (`AD-9`) and custom food `catalog_food_serving_units` are included in the backup payload (`ACTION-2`)
**Then** tapping `Create Backup` in `Settings & Data` opens Android SAF `CreateDocument` and writes a timestamped unified local backup archive
**And** tapping `Restore Backup` opens SAF `OpenDocument` and displays the `{colors.danger}` warning dialog (`"Restoring a database backup will overwrite all current local logs. Proceed?"` with `[Cancel]` and `[Overwrite & Restore]`)
**And** confirming atomically replaces the local Room database without orphaned relationships, prunes stale anomaly overrides in `CyclePreferencesStore` whose cycle start dates no longer exist (`AD-11`), and reflects restored records across `Calendar / Notes` and `Nutrition`
**And** cancelling the dialog/SAF picker leaves existing data untouched, and corrupt or schema-incompatible backup files abort with zero DB writes and display an inline `{colors.danger}` error.
