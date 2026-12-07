---
type: epic
title: "App Foundation, 3-Tab Navigation & Preserved Nutrition Experience"
parent: initiative-mynotes
covers: [R13, R14, R15]
status: done
risk: medium
---

# App Foundation, 3-Tab Navigation & Preserved Nutrition Experience

## Description

Establish the warm MyNotes theme, non-destructive Room v5 schema migration, 3-tab Bottom Navigation Bar (`Calendar / Notes`, `Nutrition`, `Settings & Data`), optional Passcode Lock (OFF by default with implicit local profile), and regression-protected Nutrition module.

## Outcome

Existing users upgrade to MyNotes v5 without losing any Nutrition or Profile records, land directly on `Calendar / Notes` via the persistent 3-tab navigation with optional passcode protection, and retain all Nutrition features with zero regression.

## Requirements

- R1 (parent R13): Top-Level Navigation Architecture — Persistent 3-tab Bottom Navigation Bar (`Calendar / Notes` default landing, `Nutrition`, `Settings & Data`) preserving state across tab switches and hidden on auth/setup/recipe detail destinations.
- R2 (parent R14): Nutrition Module Isolation & Regression Protection — Preserve all existing food logging, FTS5 search (`< 50ms`), custom foods, recipes, water `+250ml` quick-log, swipe-to-delete with Undo, CSV/TXT export, and TalkBack week-strip announcements with zero regression, alongside non-destructive Room v4→v5 migration (`daily_entries`, `period_logs`) and warm MyNotes theme tokens.
- R3 (parent R15): Optional Passcode Lock & Implicit Local Profile — Passcode Lock OFF by default with implicit single local profile; Settings toggle requires Set + Confirm 4-digit PIN to enable and current PIN verification to disable; cold start and warm-resume lock exempting in-flight SAF pickers.

## Constraints

- NFR-1, NFR-3, NFR-4: 100% offline, warm Material 3 tokens (`>= 4.5:1` contrast, Nutrition Bio-Green/Water Blue isolated to Nutrition tab), explicit `Migration(4, 5)` (`fallbackToDestructiveMigration()` prohibited).
- `AD-1`–`AD-6`, `AD-8`, `AD-9`, `AD-13`; `UX-DR1`, `UX-DR2`, `UX-DR3`, `UX-DR9`, `UX-DR11`.

## Done when

- `AppDatabase` migrates cleanly from v4 to v5 (`Migration(4, 5)` verified with `MigrationTestHelper`), warm light/dark tokens apply, 3-tab navigation lands on `Calendar / Notes` with Nutrition intact, and optional Passcode Lock toggles cleanly in Settings.

## References

- parent — _bmad-output/initiative-mynotes/initiative-mynotes.md, section Requirements
- architecture — _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
- design — _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md
- experience — _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md
