---
type: epic
title: "Adaptive Period Prediction & Cycle Settings"
parent: initiative-mynotes
covers: [R2, R8, R9, R10]
status: done
risk: low
---

# Adaptive Period Prediction & Cycle Settings

## Description

Enable users to configure baseline cycle/period lengths, view projected future cycles as distinct dashed/30%-pastel pill bars, benefit from 3–6 cycle rolling-average predictions, and review or toggle flagged anomaly cycles (`< 18d` or `> 60d`) in Settings.

## Outcome

Users see clear visual distinction between confirmed period history and upcoming projected cycles (using cold-start baseline or 3–6 cycle rolling average with anomaly filtering) and can adjust baseline or anomaly inclusion directly in Settings.

## Requirements

- R1 (parent R2): Projected Period Pill Bars — Render projected future period spans as `20dp`-high 30% pastel horizontal pill bars with `1dp` dashed stroke, rounded outer endpoints, clean week-boundary breaks, and `"Projected period day."` TalkBack announcement.
- R2 (parent R8): Cold-Start Baseline Configuration — User-configurable baseline cycle length (`28d` default, `18–60d`) and period duration (`5d` default, `1–15d`) in Settings with inline validation and calm microcopy when `< 3` cycles exist.
- R3 (parent R9): Rolling Average Adaptive Prediction — Compute `PredictedStart = LastPeriodStart + round(mean(CycleLength))` and `PredictedDuration = round(mean(BleedingDuration))` over the last `N` valid cycles (`3 <= N <= 6`) in a single pure-Kotlin UseCase (`AD-11`).
- R4 (parent R10): Anomaly Filtering — Flag cycles `< 18d` or `> 60d` as anomalies, exclude them by default, and expose per-cycle `"Include in predictions"` switches in Settings persisted in `CyclePreferencesStore`.

## Constraints

- NFR-1, NFR-3: 100% local math, zero fertility/ovulation calculators or unsolicited medical advice.
- `AD-11`, `UX-DR5`, `UX-DR10`, `UX-DR12`.

## Done when

- Pure-Kotlin Cycle Prediction UseCase passes unit tests for cold-start, 3–6 cycle rolling average, rounding, and anomaly filtering; projected pill bars render distinctly on Calendar; Settings controls validate and persist baseline and anomaly toggles.

## References

- parent — _bmad-output/initiative-mynotes/initiative-mynotes.md, section Requirements
- architecture — _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
- design — _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md
- experience — _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md
