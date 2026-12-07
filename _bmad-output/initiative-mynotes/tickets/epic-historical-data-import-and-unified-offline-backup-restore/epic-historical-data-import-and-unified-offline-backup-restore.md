---
type: epic
title: "Historical Data Import & Unified Offline Backup/Restore"
parent: initiative-mynotes
covers: [R11, R12]
status: done
risk: medium
---

# Historical Data Import & Unified Offline Backup/Restore

## Description

Enable users to import multi-year cycle and journal records from local CSV or JSON files with atomic validation, summary preview, and conflict resolution, and to export/restore unified Room database backups via Android SAF.

## Outcome

Users can safely migrate years of personal period and journal records from local CSV/JSON files without partial writes, and export or restore full local v5 backups encompassing Notes, Cycles, Profiles, and Nutrition data via Android SAF.

## Requirements

- R1 (parent R11): Flat Format Historical Data Import — Off-main-thread (`Dispatchers.IO`) UTF-8 RFC 4180 CSV and JSON parser expanding `period_start -> period_end` ranges, aborting with line-numbered errors on invalid rows, presenting a Summary Dialog and `[Merge Non-Empty]` / `[Overwrite Existing]` conflict prompt, and committing atomically in one Room `@Transaction`.
- R2 (parent R12): Full Offline Backup and Export — Update `BackupDatabaseUseCase` in lockstep with `AppDatabase` v5 (`EXPECTED_USER_VERSION = 5`, `REQUIRED_TABLES`, plus custom food `catalog_food_serving_units`), exporting/restoring via Android SAF with overwrite warning dialog, corrupt-file rejection, and pruning of stale `CyclePreferencesStore` anomaly overrides after restore.

## Constraints

- NFR-1, NFR-4: 100% local SAF I/O, atomic Room `@Transaction` writes, zero orphaned relationships, SAF pickers exempt from warm-resume passcode lock.
- `AD-9`, `AD-11`, `AD-12`, `UX-DR8`, `UX-DR10`.

## Done when

- `HistoricalImportParser` and import UseCase pass unit tests for valid CSV/JSON, error line reporting, merge/overwrite conflicts, and atomic transactions; `BackupDatabaseUseCase` v5 lockstep backup/restore and stale anomaly pruning pass unit tests.

## References

- parent — _bmad-output/initiative-mynotes/initiative-mynotes.md, section Requirements
- architecture — _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
- prd-addendum — _bmad-output/initiative-mynotes/prd-MyFoodTracker-2026-10-31/addendum.md
- design — _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md
