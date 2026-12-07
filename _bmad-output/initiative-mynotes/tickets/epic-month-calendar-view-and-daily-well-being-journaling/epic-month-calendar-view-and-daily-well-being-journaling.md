---
type: epic
title: "Month Calendar View & Daily Well-Being Journaling"
parent: initiative-mynotes
covers: [R1, R2, R3, R4, R5, R6, R7]
status: done
risk: medium
---

# Month Calendar View & Daily Well-Being Journaling

## Description

Enable users to view a responsive 7-column monthly calendar with solid confirmed period pill bars and up to 3 category status dots, and tap any day (`<= 100ms`) to log period status/flow, mood/energy/sleep/symptom check-in chips, and freeform journal notes in the Unified Daily Entry Sheet.

## Outcome

Users land on a calm, 60fps monthly calendar that visualizes confirmed period spans and well-being dots at a glance, and complete daily check-ins or freeform notes in under 15 seconds with automatic local persistence.

## Requirements

- R1 (parent R1): Default Month Calendar Display — 7-column locale-aware monthly calendar grid with today ring, horizontal swipe and chevron month pagination, calm empty microcopy, tablet `640dp` constraint, and 200% font scaling.
- R2 (parent R2): Confirmed Period Pill Bars — `20dp`-high solid crimson horizontal pill bars (`gap <= 1` day spans) with rounded outer endpoints, `0px` inner corners, and clean week-boundary row breaks.
- R3 (parent R3): Category Status Dots — Up to 3 `6dp` circular dots beneath the period bar slot using deterministic priority (`Symptoms > Mood > Wellness/Energy/Sleep > Freeform-only`) with TalkBack descriptions.
- R4 (parent R4): Daily Sheet Invocation & Persistence — Tapping any date cell opens `DailyEntryBottomSheet` within `<= 100ms` populated with existing data and commits edits atomically to Room DB in `<= 100ms` on `Done` or dismissal.
- R5 (parent R5): Instant Period Toggle & Flow Intensity Selector — Tier 1 "Period active today" switch revealing 4-state flow selector (`Spotting`, `Light`, `Medium` [default], `Heavy`); toggling off deletes the day's period log.
- R6 (parent R6): Structured Quick Check-in Chips — Tier 2 single-tap `>= 48dp` toggleable chips for Mood, Energy & Sleep, and multi-select Physical Symptoms.
- R7 (parent R7): Freeform Journal Text Area — Tier 3 expandable plain-text journal canvas (`16sp`, `1.5` line height, no character limit) auto-saving on sheet save/dismissal without creating empty records.

## Constraints

- NFR-1, NFR-2, NFR-3: 100% offline, 60fps calendar rendering, `<= 100ms` open/save latency, calm microcopy, Reduce Motion support, `>= 48dp` touch targets.
- `UX-DR4`, `UX-DR5`, `UX-DR6`, `UX-DR7`, `UX-DR11`, `UX-DR12`.

## Done when

- `CalendarFragment` renders the 7-column grid, confirmed period pill bars, and prioritized status dots at 60fps with TalkBack descriptions, and `DailyEntryBottomSheet` persists period flow, chips, and freeform notes atomically in `<= 100ms`.

## References

- parent — _bmad-output/initiative-mynotes/initiative-mynotes.md, section Requirements
- architecture — _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
- design — _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md
- experience — _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md
