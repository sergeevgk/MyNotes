---
type: initiative
title: "MyNotes — Personal Well-Being Journaling & Period Companion"
sources:
  - _bmad-output/initiative-mynotes/prd-MyFoodTracker-2026-10-31/prd-MyFoodTracker-2026-10-31.md
companions:
  - _bmad-output/initiative-mynotes/prd-MyFoodTracker-2026-10-31/addendum.md
  - _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
  - _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md
  - _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md
status: in-progress
risk: medium
---

# MyNotes — Personal Well-Being Journaling & Period Companion

## Description

MyNotes (evolved from MyFoodTracker) delivers a calm, distraction-free, 100% offline personal journaling companion centered on well-being, body rhythm, and health condition notes with unobtrusive period tracking as the primary daily experience, while preserving the existing food, macro, recipe, and water tracker intact as an isolated secondary tab.

## Outcome

A user logs a daily well-being check-in or period status in under 15 seconds on a calm monthly calendar, sees adaptive cycle onset projections within ±2 days after 3 recorded cycles, imports multi-year CSV/JSON history without data loss, and retains all existing Nutrition flows with zero regression.

## Requirements

- R1 (FR-1): Default Month Calendar Display — Render a standard 7-column (Monday or Sunday start per device locale) monthly calendar grid upon startup (after optional authentication), with today highlighted and horizontal swipe or previous/next chevron month pagination.
- R2 (FR-2): Continuous Multi-Day Period Pill Bars — Render period spans across the calendar grid as continuous horizontal pill bars with rounded outer endpoints: solid crimson for confirmed past periods (breaking cleanly at week boundaries and continuing on the next row) and a visually distinct dashed border / 30% opacity pastel fill for projected future periods.
- R3 (FR-3): Category Status Dots — Render up to 3 compact category status dots beneath the day numeral when notes or check-ins exist for that date (green for energy/sleep/wellness, purple/blue for mood, amber/orange for physical symptoms, neutral for freeform-only text).
- R4 (FR-4): Daily Sheet Invocation & Persistence — Tapping any date cell opens the Unified Daily Entry Sheet populated with existing records for that date, displaying the formatted target date header, and committing changes to Room DB within 100ms on dismissal or Save.
- R5 (FR-5): Instant Period Toggle & Flow Intensity Selector — Provide an instant "Period active today" toggle at the top of the Daily Entry Sheet that reveals a 4-state flow intensity selector (`Spotting`, `Light`, `Medium` [default], `Heavy`); toggling off removes period active status for that day.
- R6 (FR-6): Structured Quick Check-in Chips — Provide single-tap toggleable chip sets for Mood (`Pleasant`, `Neutral`, `Unpleasant`), Energy & Sleep (`Well-rested`, `Tired`, `High energy`, `Low energy`), and multi-select Physical Symptoms (`Cramps`, `Headache`, `Bloating`, `Backache`, `Tender breasts`).
- R7 (FR-7): Freeform Journal Text Area — Provide an expandable, distraction-free multi-line plain-text editor within the Daily Entry Sheet without character limits, auto-saving content without requiring separate submission.
- R8 (FR-8): Cold-Start Baseline Configuration — Provide user-configurable baseline cycle length (default 28 days, valid 18–60d) and period duration (default 5 days, valid 1–15d) in Settings for projecting future periods when fewer than 3 completed cycles are logged.
- R9 (FR-9): Rolling Average Adaptive Prediction — Compute projected cycle start dates using a rolling average of the last N completed cycles (3 <= N <= 6) once >= 3 completed cycles exist, and predict bleeding duration as the rounded mean bleeding length of those N cycles.
- R10 (FR-10): Anomaly Filtering — Tag any historical cycle interval < 18 days or > 60 days as an anomaly and exclude it from rolling average calculations unless the user explicitly toggles "Include in predictions" in Settings.
- R11 (FR-11): Flat Format Historical Data Import — Parse and import structured historical records from local UTF-8 CSV or JSON files (`date`, `record_type`, optional `flow_intensity`, `symptoms`, `note`), reconstruct contiguous period spans and daily notes atomically, and show a summary preview dialog (plus conflict resolution or line-numbered error feedback) before committing.
- R12 (FR-12): Full Offline Backup and Export — Export and restore the unified Room database (encompassing notes, cycles, profiles, and food tracking) to user-selected local storage via Android SAF, creating a timestamped local backup and restoring cleanly without orphaned relationships.
- R13 (FR-13): Top-Level Navigation Architecture — Provide a persistent 3-tab Bottom Navigation Bar with `Calendar / Notes` (default landing view), `Nutrition` (preserved Food Tracker module), and `Settings & Data`, preserving scroll and active state across tab switches.
- R14 (FR-14): Nutrition Module Isolation & Regression Protection — Preserve existing food logging, FTS5 food catalog search (< 50ms), custom food creation, reusable recipes, weekly/monthly nutrition navigation, water `+250ml` quick-logging, and CSV/TXT export views, ViewModels, and database tables with zero feature regression.
- R15 (FR-15): Optional App Lock & Implicit Local Profile — App Lock is OFF by default, auto-loading an implicit single local profile directly to `Calendar / Notes`. When enabled in Settings (requiring enrolled OS biometric or device credential to turn ON, and immediate `BiometricPrompt` confirmation to turn OFF), prompt via AndroidX `BiometricPrompt` (`BIOMETRIC_WEAK | DEVICE_CREDENTIAL`) on cold start and warm-resume (exempting in-flight SAF file pickers and external biometric prompts), with self-healing fallback if OS credentials are removed.

## Constraints

- NFR-1 (Data Privacy & Local Sovereignty): All journal entries, period records, health notes, and nutrition logs stay strictly in local Room storage; zero network requests, analytics SDKs, or telemetry.
- NFR-2 (Performance & Frame Rate): Month Calendar renders at 60fps; date cell tap-to-sheet latency <= 100ms; FTS5 food autocomplete < 50ms; App Lock uses OS `BiometricPrompt` with zero custom PBKDF2 hashing or main-thread crypto blocking.
- NFR-3 (Aesthetic & Ergonomic Simplicity): Soft, warm tones with muted greens and understated rose accents; high-contrast neon colors, dense decoration, streak gamification, and unsolicited medical advice are forbidden.
- NFR-4 (Database Integrity): Non-destructive Room schema migration from v4 to v5+ preserving all existing food, recipe, water, and profile records (`fallbackToDestructiveMigration()` prohibited).
- Architecture & UX Invariants: Clean Architecture + MVVM (`AD-1`–`AD-13` in Architecture Spine) and Material 3 warm tokens / accessibility (`UX-DR1`–`UX-DR12` in `DESIGN.md` & `EXPERIENCE.md`).

## Done when

- A user logs a daily well-being check-in or period status in under 15 seconds on the default Calendar / Notes tab.
- Confirmed period spans and 3–6 cycle rolling-average projected spans render cleanly on the 7-column calendar with anomaly filtering in Settings.
- Valid UTF-8 CSV/JSON historical files import atomically with preview and conflict resolution, and unified v5 Room backups export and restore cleanly via SAF.
- All existing Nutrition flows pass with zero regression under the 3-tab navigation and optional passcode lock.

## Boundaries

- Must not add fertility/ovulation calculators, BBT charting, unsolicited medical/lifestyle advice, social/cloud sync, ads, or streak gamification.
- Must not redesign or merge existing Nutrition views and business logic into the calendar view.

## References

- prd — _bmad-output/initiative-mynotes/prd-MyFoodTracker-2026-10-31/prd-MyFoodTracker-2026-10-31.md
- prd-addendum — _bmad-output/initiative-mynotes/prd-MyFoodTracker-2026-10-31/addendum.md
- architecture — _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
- design — _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md
- experience — _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md
- brief — _bmad-output/initiative-mynotes/brief-MyFoodTracker-2026-08-02/brief-MyFoodTracker-2026-08-02.md
- spec — _bmad-output/initiative-mynotes/spec-myfoodtracker/spec-myfoodtracker.md
- simplification-plan — docs/codebase-simplification-plan.md

## Notes

- Action item: [Future Epic, owner: Sally (UX Designer)] Refactor Dashboard UI hierarchy to place calendar navigation at the top and compact macro/water/user cards to maximize diary viewport
- Decision: (2026-12-09) Adopted `docs/codebase-simplification-plan.md` as Epic 6 (5 sequential stories); superseded 4-digit PIN/PBKDF2 with AndroidX `BiometricPrompt`, locked portrait orientation, and froze TalkBack support.
- Decision: (2026-12-11) Adopted user feedback `feedback/09.12.2026.txt` items #0–#6 as Epic 7 (2 sequential stories after `6.6`): dark-mode period switch fix, Energy-only chips, `Swinging` mood, expanded Physical symptoms + separate Digestive system category, green-to-red Mood/Energy/Symptoms calendar dots (combined negative symptom count), and ≤40% compact calendar with pre-selected today inline summary and Cycle Day.
- Decision: (2026-12-15) Amended `AD-1` and `AD-4` (in Architecture Spine and `AGENTS.md`) to allow ViewModels to inject `domain/repository/*` interfaces directly for single-call CRUD/queries instead of 1-line pass-through UseCases, and planned Epic 8 (3 sequential stories: Settings IO ports + `DataPortabilityViewModel`, unified `DailyEntryRepository`, and Nutrition pass-through cleanup + `recentFoods()` localization) scoped to the 2-business-area product envelope (Health + Logs).
- Parked: (2026-12-11) Future epic candidate from `feedback/09.12.2026.txt` (Product Direction #1) — correlate Digestive system symptom days with same-day and previous-day logged meals (e.g., lookup/filter from Meals screen) to identify trigger meals.
