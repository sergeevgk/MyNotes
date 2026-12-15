---
type: epic
title: "Compact Calendar, State Encoding & Expanded Check-In"
parent: initiative-mynotes
covers: [R1, R3, R4, R5, R6, R7]
okrs: []
invariants: [INV-1, INV-2, INV-3, INV-4]
sources:
  - _bmad-output/initiative-mynotes/initiative-mynotes.md
  - feedback/09.12.2026.txt
  - feedback/1.jpg
  - feedback/2.jpg
  - feedback/3.jpg
companions:
  - _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
  - _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md
  - _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md
after: []
refined: true
status: done
risk: medium
---

# Compact Calendar, State Encoding & Expanded Check-In

## Description

Deliver the December 2026 user feedback batch (`feedback/09.12.2026.txt`, items #0–#6) across daily check-in and the monthly calendar: fix dark-theme period switch visibility, streamline Energy chips, add `Swinging` mood, expand Physical symptoms and introduce a separate Digestive system category, replace generic category dots with green-to-red state dots for Mood, Energy, and combined Symptoms, and compact the calendar to at most 40% of screen height with a pre-selected inline day summary panel showing Cycle Day, flow, badges, and notes.

## Outcome

A user sees at a glance on a compact monthly calendar how their Mood, Energy, and combined Symptoms trended (green to red), inspects any logged day's Cycle Day and details inline without opening a bottom sheet, and logs expanded Physical and Digestive symptoms with visible dark-mode controls and zero Room schema changes.

## Invariants

- **INV-1 — Room v5 Schema Compatibility:** `AppDatabase` shall remain at `version = 5` with `exportSchema = true` and unchanged `BackupDatabaseUseCase` lockstep constants.
- **INV-2 — Pure Kotlin Domain:** `domain/` shall contain zero `android.*` or `androidx.*` imports.
- **INV-3 — Portrait-Only & Frozen TalkBack:** UI changes shall target portrait orientation only and add zero custom TalkBack formatters or `announceForAccessibility` calls.
- **INV-4 — No Automated Emulator Runs:** Verification shall use `testDebugUnitTest`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest`, deferring visual checks to manual device testing.

## Requirements

- **E07-REQ-01 — Dark-Mode Period Switch Contrast:** `DailyEntryBottomSheet` shall render the period-active switch track and thumb visibly in dark theme for both checked and unchecked states.
- **E07-REQ-02 — Energy Section Simplification:** `DailyEntryBottomSheet` shall label the section `Energy` and display only single-select `High energy` and `Low energy` chips.
- **E07-REQ-03 — Legacy Sleep Data Preservation:** IF a stored `DailyEntry` contains legacy `sleepQuality` data, THEN `DailyEntryRepository` shall preserve it without schema changes or errors.
- **E07-REQ-04 — Swinging Mood Option:** `DailyEntryBottomSheet` shall offer single-select Mood chips `Pleasant`, `Neutral`, `Unpleasant`, and `Swinging` and persist the selected value.
- **E07-REQ-05 — Physical Symptoms Expansion:** `DailyEntryBottomSheet` shall display `Physical symptoms` chips: `Abdominal cramps`, `Tender breasts`, `Low back pain`, `Headache`, `Acne`, `Fatigue`, `Insomnia`, `Spotting`, `Feel good`.
- **E07-REQ-06 — Digestive System Category:** `DailyEntryBottomSheet` shall display a separate `Digestive system` section: `Bloating`, `Nausea`, `Constipation`, `Diarrhea`, `Gas`, `Stomach pain`, `Reflux`.
- **E07-REQ-07 — Combined Symptom Persistence:** `DailyEntryViewModel` shall persist selected `Physical symptoms` and `Digestive system` chips together in `DailyEntry.symptoms` without migrating `AppDatabase`.
- **E07-REQ-08 — Compact Month Calendar Height:** `CalendarFragment` shall render the month calendar grid within 40% of viewport height using compact cell spacing and minimal bottom indicator padding.
- **E07-REQ-09 — Traffic-Light Mood & Energy Dots:** `CalendarDayAdapter` shall render green-to-red status dots for logged Mood (`Pleasant`, `Neutral`, `Swinging`, `Unpleasant`) and Energy (`High energy`, `Low energy`).
- **E07-REQ-10 — Combined Traffic-Light Symptom Dot:** WHEN a day has a logged entry, `CalendarDayAdapter` shall color the Symptoms dot green (0), yellow (1–2), or red (>2 negative symptoms).
- **E07-REQ-11 — Positive & Empty Day Dot Rules:** `CalendarDaySummary` shall exclude `Feel good` from negative symptom counts and omit all status dots on days with no user-logged entry.
- **E07-REQ-12 — Pre-Selected Today Inline Panel:** WHEN `CalendarFragment` opens, it shall pre-select today and render an inline summary panel below the calendar showing Cycle Day, flow, badges, and note.
- **E07-REQ-13 — Tap-to-Inspect Logged Day:** WHEN the user taps an unselected day with logged data, `CalendarFragment` shall select that day and update the inline summary panel.
- **E07-REQ-14 — Tap-Again-to-Edit Selected Day:** WHEN the user taps the already-selected day with logged data, `CalendarFragment` shall open `DailyEntryBottomSheet` as the sole edit trigger.
- **E07-REQ-15 — Empty & Predicted Day Immediate Add:** IF the user taps a day with no logged data (including predicted period days), THEN `CalendarFragment` shall open `DailyEntryBottomSheet` immediately.

## Story Coverage Matrix

| Story | Chunky Vertical Slice | Requirements Covered | Binding Invariants | OKRs Moved |
| --- | --- | --- | --- | --- |
| **S1** | Expanded Daily Entry check-in categories & dark-mode period switch fix | E07-REQ-01, E07-REQ-02, E07-REQ-03, E07-REQ-04, E07-REQ-05, E07-REQ-06, E07-REQ-07 | INV-1, INV-2, INV-3, INV-4 | — |
| **S2** | Compact calendar layout, traffic-light status dots & inline day summary | E07-REQ-08, E07-REQ-09, E07-REQ-10, E07-REQ-11, E07-REQ-12, E07-REQ-13, E07-REQ-14, E07-REQ-15 | INV-1, INV-2, INV-3, INV-4 | — |

## Done when

- `DailyEntryBottomSheet` renders a visible dark-mode period switch, `Energy` (`High energy`, `Low energy`), 4-state Mood (`Pleasant`, `Neutral`, `Unpleasant`, `Swinging`), expanded `Physical symptoms`, and separate `Digestive system` chips with `AppDatabase` remaining at v5.
- `CalendarFragment` occupies <=40% of portrait screen height, shows green-to-red Mood/Energy/combined-Symptoms dots (0 negative = green, 1–2 = yellow, >2 = red; `Feel good` excluded; no dots on empty days), pre-selects today with Cycle Day and details inline, edits only on second tap of a selected logged day, and opens Add immediately on empty or predicted-only days.
- `./gradlew testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` passes and manual physical-device visual checks are documented.

## Boundaries

- Non-goal: Digestive symptom & trigger meal correlation lookup (`feedback/09.12.2026.txt`, Product Direction #1) is parked for a future epic.
- Non-goal: Do not add an explicit Edit button to the inline day summary panel; tapping the already-selected day is the sole edit trigger.
- Non-goal: Do not bump `AppDatabase` schema version or drop the `daily_entries.sleepQuality` column.

## References

- parent — _bmad-output/initiative-mynotes/initiative-mynotes.md, section Requirements
- feedback — feedback/09.12.2026.txt
- reference-ui — feedback/1.jpg
- reference-symptoms — feedback/2.jpg
- current-issue — feedback/3.jpg
- architecture — _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md, section Invariants & Rules
- design — _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md, section Components
- experience — _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md, section Key Flows

## Notes

- Decision: (2026-12-11) User confirmed all product/UX calls directly in PO intake (symptom lists, green-to-red encoding, combined negative symptom count with `Feel good` excluded, pre-selected today, tap-again-only edit, Cycle Day in inline panel); skipped separate `prd-epic` and `ux-epic` runs.
