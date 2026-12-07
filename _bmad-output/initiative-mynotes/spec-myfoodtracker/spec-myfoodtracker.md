---
type: spec
title: "MyNotes (MyFoodTracker) Canonical Spec"
created: 2026-11-13
id: SPEC-myfoodtracker
companions:
  - glossary.md
  - ../../planning-artifacts/architecture/architecture-MyFoodTracker-2026-09-06/ARCHITECTURE-SPINE.md
  - ../../planning-artifacts/prds/prd-MyFoodTracker-2026-10-31/addendum.md
  - ../../project-context.md
sources:
  - ../../planning-artifacts/prds/prd-MyFoodTracker-2026-10-31/prd.md
---

> **Canonical contract.** This SPEC and the files in `companions:` are the complete, preservation-validated contract for what to build, test, and validate. Source documents listed in frontmatter are for traceability only — consult them only if you need narrative rationale or prose color this contract intentionally omits.

# MyNotes (MyFoodTracker)

## Why

**A vision to realize and a pain to solve.** Commercial health, mood, and period trackers overwhelm users with ads, subscription paywalls, pseudo-scientific fertility/lifestyle advice, and data-broker harvesting of sensitive records. **MyNotes** (evolved from MyFoodTracker) delivers a calm, distraction-free, 100% offline personal journaling companion with unobtrusive period tracking as the primary daily experience, while keeping the existing food, macro, recipe, and water tracker intact as an isolated secondary tab.

## Capabilities

- **CAP-1**
  - **intent:** User lands on a 7-column, locale-aware 1-month Calendar Grid and paginates between months via horizontal swipe or chevron controls.
  - **success:** Opening the app after authentication displays the current month with today highlighted, and swiping or tapping chevrons switches months cleanly.
- **CAP-2**
  - **intent:** System renders multi-day period spans across the Calendar Grid as continuous horizontal pill bars with rounded outer endpoints.
  - **success:** Confirmed past spans render in solid crimson, week-boundary spans wrap cleanly onto the next row, and projected future spans render with a distinct dashed or 30% opacity pastel style.
- **CAP-3**
  - **intent:** System renders up to 3 compact category status dots beneath each date numeral summarizing logged notes and check-ins.
  - **success:** Cells show green (wellness/energy/sleep), purple/blue (mood), amber/orange (symptoms), or neutral (freeform-only) dots capped at 3 per cell in deterministic priority order.
- **CAP-4**
  - **intent:** User taps any date cell to open a Unified Daily Entry Sheet pre-populated with that day's records and persists edits locally on save or dismissal.
  - **success:** Sheet displays the formatted target date and existing state within 100ms of tap, and dismissing or tapping Save commits changes to Room DB within 100ms.
- **CAP-5**
  - **intent:** User toggles active period status for a date and selects flow intensity from four states.
  - **success:** Toggling "Period Active" enables `Spotting`, `Light`, `Medium` (default), and `Heavy` options; toggling off removes the active period record for that day.
- **CAP-6**
  - **intent:** User records rapid structured self-assessments using categorized check-in chips.
  - **success:** Sheet provides Mood (`Pleasant`, `Neutral`, `Unpleasant`), Energy & Sleep (`Well-rested`, `Tired`, `High energy`, `Low energy`), and multi-select Symptom chips (`Cramps`, `Headache`, `Bloating`, `Backache`, `Tender breasts`) that toggle active state on tap.
- **CAP-7**
  - **intent:** User writes unstructured daily thoughts in an expandable plain-text journal area inside the Daily Entry Sheet.
  - **success:** Editor accepts multi-line plain text with no character limit and auto-saves on sheet save or dismissal without a separate submit action.
- **CAP-8**
  - **intent:** System projects upcoming periods using a user-configurable cold-start baseline before sufficient cycle history exists.
  - **success:** Baseline defaults to 28-day cycle and 5-day duration, is editable in Settings, and drives projections whenever fewer than 3 completed cycles are logged.
- **CAP-9**
  - **intent:** System computes adaptive next-cycle start and duration projections from a rolling average of recent completed cycles.
  - **success:** With `>= 3` valid completed cycles, projected start equals `LastPeriodStart + round(mean(last 3..6 cycle lengths))` and projected duration equals `round(mean(last 3..6 bleeding durations))`.
- **CAP-10**
  - **intent:** System filters abnormal cycle intervals from rolling-average predictions unless manually included by the user.
  - **success:** Cycles `< 18` days or `> 60` days are tagged as anomalies and excluded from prediction averages unless the user toggles "Include in predictions".
- **CAP-11**
  - **intent:** User imports multi-year historical period and journal records from a local RFC 4180 CSV or JSON array file.
  - **success:** Importer validates all rows off the main thread, displays a pre-commit count summary (cycles and notes), and commits atomically via date-level merge without losing existing notes or leaving partial writes on error.
- **CAP-12**
  - **intent:** User exports and restores a unified local backup archive encompassing Notes, Cycles, and Nutrition data.
  - **success:** Backup creates a timestamped local SQLite snapshot and restore replaces local records cleanly with zero orphaned relationships.
- **CAP-13**
  - **intent:** User navigates between Calendar/Notes, Nutrition, and Settings via a persistent 3-tab bottom navigation bar, gated by an optional launch passcode lock.
  - **success:** Cold launch (after optional passcode unlock) lands on Calendar/Notes, switching tabs preserves each tab's state, and auth/detail screens hide the bottom navigation bar.
- **CAP-14**
  - **intent:** User accesses all existing food, macro, FTS5 catalog search, recipe, and water tracking features inside the Nutrition tab without regression.
  - **success:** All existing Nutrition flows and database tables function identically to pre-MyNotes builds.

## Constraints

- **100% Offline & Private:** All journal, cycle, and nutrition records stay strictly in local on-device storage; network requests, ad SDKs, and analytics/telemetry are prohibited.
- **Non-Destructive Schema Evolution:** `AppDatabase` migrations from `v4` to `v5+` must execute non-destructively via explicit Room `Migration`s (`fallbackToDestructiveMigration()` prohibited).
- **UI Responsiveness:** Month Calendar rendering maintains 60fps; date-cell tap-to-sheet open and save-to-DB commit each complete within `100ms`.
- **Visual Calm:** UI uses soft, warm undertones with muted greens and understated rose accents; high-contrast neon colors and dense visual decoration are prohibited.
- **Architectural & Project Rules:** Downstream implementation must obey `AD-1`–`AD-13` in `ARCHITECTURE-SPINE.md`, schema/math/import formats in `addendum.md`, and build/testing rules (including no automated emulator runs) in `project-context.md`.

## Non-goals

- **No Fertility or Conception Features:** No fertile-window calculators, ovulation flowers, basal body temperature charting, or conception probability algorithms.
- **No Unsolicited Health Advice:** No automated lifestyle tips, medical recommendations, or in-app articles.
- **No Social, Cloud, or Task Features:** No community feeds, mandatory cloud sync/accounts, or GTD/to-do reminders.
- **No Nutrition Redesign:** Existing food tracking views and business logic will not be redesigned or merged into the calendar view.
- **Deferred Beyond v1 MVP:** Direct reverse-engineering of proprietary third-party binary backups, automated cloud backups (WebDAV/Nextcloud/Drive), week/year calendar zoom heatmaps, rich-text/Markdown note formatting, and DB-backed cycle config storage.

## Success signal

- A user logs a daily well-being check-in or period status in under 15 seconds (`SM-1`), regular-cycle onset projections fall within `±2` days after 3 recorded cycles (`SM-2`), 100% of valid CSV/JSON historical rows import without data loss (`SM-3`), and all existing Nutrition flows pass with zero regression — without optimizing for session duration (`SM-C1`) or streak/notification gamification (`SM-C2`).
