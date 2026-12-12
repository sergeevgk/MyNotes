---
id: 1
type: story
title: "Expanded Daily Entry Check-In & Dark-Mode Period Switch Fix"
parent: epic-compact-calendar-state-encoding-and-expanded-check-in
covers: [E07-REQ-01, E07-REQ-02, E07-REQ-03, E07-REQ-04, E07-REQ-05, E07-REQ-06, E07-REQ-07]
okrs: []
invariants: [INV-1, INV-2, INV-3, INV-4]
context:
  - feedback/09.12.2026.txt
  - feedback/2.jpg
  - _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md
  - _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md
  - _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
after: ["6.6"]
refined: true
hitl: false
risk: low
---

# Expanded Daily Entry Check-In & Dark-Mode Period Switch Fix

## Description

Fix the invisible dark-mode period toggle switch and update the Daily Entry check-in chip sets: streamline Energy to `High energy` and `Low energy`, add `Swinging` mood, expand Physical symptoms per `feedback/2.jpg`, and separate Digestive system symptoms while keeping Room v5 unchanged.

## Requirements

- **E07-REQ-01 — Dark-Mode Period Switch Contrast:** `DailyEntryBottomSheet` shall render the period-active switch track and thumb visibly in dark theme for both checked and unchecked states.
- **E07-REQ-02 — Energy Section Simplification:** `DailyEntryBottomSheet` shall label the section `Energy` and display only single-select `High energy` and `Low energy` chips.
- **E07-REQ-03 — Legacy Sleep Data Preservation:** IF a stored `DailyEntry` contains legacy `sleepQuality` data, THEN `DailyEntryRepository` shall preserve it without schema changes or errors.
- **E07-REQ-04 — Swinging Mood Option:** `DailyEntryBottomSheet` shall offer single-select Mood chips `Pleasant`, `Neutral`, `Unpleasant`, and `Swinging` and persist the selected value.
- **E07-REQ-05 — Physical Symptoms Expansion:** `DailyEntryBottomSheet` shall display `Physical symptoms` chips: `Abdominal cramps`, `Tender breasts`, `Low back pain`, `Headache`, `Acne`, `Fatigue`, `Insomnia`, `Spotting`, `Feel good`.
- **E07-REQ-06 — Digestive System Category:** `DailyEntryBottomSheet` shall display a separate `Digestive system` section: `Bloating`, `Nausea`, `Constipation`, `Diarrhea`, `Gas`, `Stomach pain`, `Reflux`.
- **E07-REQ-07 — Combined Symptom Persistence:** `DailyEntryViewModel` shall persist selected `Physical symptoms` and `Digestive system` chips together in `DailyEntry.symptoms` without migrating `AppDatabase`.

## Invariants & Boundaries

- Binding invariants: `INV-1` (Room v5 Schema Compatibility), `INV-2` (Pure Kotlin Domain), `INV-3` (Portrait-Only & Frozen TalkBack), `INV-4` (No Automated Emulator Runs)
- Must not change: `AppDatabase` version (remains v5), Period Flow selector (`Spotting`, `Light`, `Medium`, `Heavy`), or historical CSV/JSON import compatibility with existing symptom keys (`cramps`, `backache`, `bloating`, `headache`, `tender_breasts`).

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E07-REQ-01 | Open Daily Entry in dark theme; toggle Period switch OFF and ON | Track and thumb are visibly distinguishable in both states | Manual device dark-theme check |
| E07-REQ-02 | Open Daily Entry; tap `High energy` then `Low energy` | Section header reads `Energy`; only one chip stays selected | JVM unit test (`DailyEntryViewModel`) + manual UI check |
| E07-REQ-03 | Load and re-save a `DailyEntry` with existing `sleepQuality` value | Stored `sleepQuality` remains intact without DB error | JVM unit test (`DailyEntryViewModel`) |
| E07-REQ-04 | Select `Swinging` mood and dismiss/save | `DailyEntry.mood` persists `swinging` and re-hydrates checked | JVM unit test (`DailyEntryViewModel`) |
| E07-REQ-05 / E07-REQ-06 / E07-REQ-07 | Select chips across both `Physical symptoms` and `Digestive system` and save | Both sections render separately and persist combined in `DailyEntry.symptoms` | JVM unit test (`DailyEntryViewModel`) + `:app:assembleDebug` |

Verify: `./gradlew testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` passes, and a manual dark-theme check confirms the period switch, `Energy`, `Swinging` mood, expanded `Physical symptoms`, and separate `Digestive system` sections render and persist.

## References

- parent — _bmad-output/initiative-mynotes/tickets/epic-compact-calendar-state-encoding-and-expanded-check-in/epic-compact-calendar-state-encoding-and-expanded-check-in.md, section Requirements
- feedback — feedback/09.12.2026.txt
- reference-symptoms — feedback/2.jpg
- design — _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md, section Components
- experience — _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md, section Key Flows
- architecture — _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md, section Invariants & Rules

## Notes

- Compatibility note: keep existing persisted symptom string keys (`cramps`, `backache`, `bloating`, `headache`, `tender_breasts`) mapped to their updated display labels (`Abdominal cramps`, `Low back pain`, `Bloating`, `Headache`, `Tender breasts`) so existing records and CSV/JSON imports stay intact.
