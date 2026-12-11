---
id: 2
type: story
title: "Compact Calendar, Traffic-Light Dots & Inline Day Summary"
parent: epic-compact-calendar-state-encoding-and-expanded-check-in
covers: [E07-REQ-08, E07-REQ-09, E07-REQ-10, E07-REQ-11, E07-REQ-12, E07-REQ-13, E07-REQ-14, E07-REQ-15]
okrs: []
invariants: [INV-1, INV-2, INV-3, INV-4]
context:
  - feedback/09.12.2026.txt
  - feedback/1.jpg
  - feedback/3.jpg
  - _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md
  - _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md
  - _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
after: [1]
refined: true
hitl: false
risk: medium
---

# Compact Calendar, Traffic-Light Dots & Inline Day Summary

## Description

Compact the monthly calendar grid to at most 40% of screen height, replace generic category dots with green-to-red Mood, Energy, and combined-Symptoms dots, and render a pre-selected inline day summary panel below the calendar with Cycle Day, tap-again-to-edit, and immediate add on empty or predicted days.

## Requirements

- **E07-REQ-08 — Compact Month Calendar Height:** `CalendarFragment` shall render the month calendar grid within 40% of viewport height using compact cell spacing and minimal bottom indicator padding.
- **E07-REQ-09 — Traffic-Light Mood & Energy Dots:** `CalendarDayAdapter` shall render green-to-red status dots for logged Mood (`Pleasant`, `Neutral`, `Swinging`, `Unpleasant`) and Energy (`High energy`, `Low energy`).
- **E07-REQ-10 — Combined Traffic-Light Symptom Dot:** WHEN a day has a logged entry, `CalendarDayAdapter` shall color the Symptoms dot green (0), yellow (1–2), or red (>2 negative symptoms).
- **E07-REQ-11 — Positive & Empty Day Dot Rules:** `CalendarDaySummary` shall exclude `Feel good` from negative symptom counts and omit all status dots on days with no user-logged entry.
- **E07-REQ-12 — Pre-Selected Today Inline Panel:** WHEN `CalendarFragment` opens, it shall pre-select today and render an inline summary panel below the calendar showing Cycle Day, flow, badges, and note.
- **E07-REQ-13 — Tap-to-Inspect Logged Day:** WHEN the user taps an unselected day with logged data, `CalendarFragment` shall select that day and update the inline summary panel.
- **E07-REQ-14 — Tap-Again-to-Edit Selected Day:** WHEN the user taps the already-selected day with logged data, `CalendarFragment` shall open `DailyEntryBottomSheet` as the sole edit trigger.
- **E07-REQ-15 — Empty & Predicted Day Immediate Add:** IF the user taps a day with no logged data (including predicted period days), THEN `CalendarFragment` shall open `DailyEntryBottomSheet` immediately.

## Invariants & Boundaries

- Binding invariants: `INV-1` (Room v5 Schema Compatibility), `INV-2` (Pure Kotlin Domain), `INV-3` (Portrait-Only & Frozen TalkBack), `INV-4` (No Automated Emulator Runs)
- Must not change: confirmed and projected period pill bar rendering, rolling-average cycle prediction math, or bottom navigation tabs.
- Must not add: an explicit Edit button in the inline summary panel (tapping the already-selected day is the sole edit trigger).

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E07-REQ-08 | Open Calendar tab on portrait phone | Calendar grid occupies <=40% viewport height with tight cell rows matching `feedback/1.jpg` | Manual device check |
| E07-REQ-09 | Log Mood (`Pleasant`, `Neutral`, `Swinging`, `Unpleasant`) and Energy (`High energy`, `Low energy`) | Mood dot steps green → yellow → orange → red; Energy dot shows green or red | JVM unit test (`CalendarDaySummary` / ViewModel) + manual check |
| E07-REQ-10 / E07-REQ-11 | Test days with: no entry; note/mood only (0 symptoms); `Feel good` only; 1 Physical + 1 Digestive; 3 combined symptoms | Empty day shows 0 dots; 0 negative or `Feel good` shows green; 2 combined shows yellow; 3 combined shows red | JVM unit test |
| E07-REQ-12 | Open Calendar tab cold | Today is selected; inline panel displays formatted date, Cycle Day (when a prior period exists), flow, badges, and note | JVM unit test + manual device check |
| E07-REQ-13 / E07-REQ-14 | Tap another logged day once, then tap it a second time | First tap updates inline panel only; second tap opens `DailyEntryBottomSheet` | JVM unit test (`CalendarViewModel`) + manual device check |
| E07-REQ-15 | Tap an empty day or a predicted-only period day | `DailyEntryBottomSheet` opens immediately on first tap | JVM unit test (`CalendarViewModel`) + manual device check |

Verify: `./gradlew testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` passes, and a manual portrait device check confirms the <=40% calendar height, traffic-light dots, pre-selected today inline summary with Cycle Day, tap-again-to-edit, and immediate add on empty/predicted days.

## References

- parent — _bmad-output/initiative-mynotes/tickets/epic-compact-calendar-state-encoding-and-expanded-check-in/epic-compact-calendar-state-encoding-and-expanded-check-in.md, section Requirements
- feedback — feedback/09.12.2026.txt
- reference-ui — feedback/1.jpg
- current-issue — feedback/3.jpg
- design — _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md, section Components
- experience — _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md, section Key Flows
- architecture — _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md, section Invariants & Rules
