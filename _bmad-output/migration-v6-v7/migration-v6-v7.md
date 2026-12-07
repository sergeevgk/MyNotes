---
type: migration
title: "Migration v6 to v7 — MyNotes"
status: done
created: 2026-12-07
---

# Migration Plan: BMAD v6 → v7 (`MyFoodTracker` / `MyNotes`)

## Backup
- **Backup path:** `.v6-v7-migration-backup-20261207-2000/` (contains `_bmad/` and `_bmad-output/`, 70 files verified, protected by `.gitignore` holding `*`, never committed).

## Decisions & Answers
| Question | Answer | Reason |
|---|---|---|
| Source folders (`_bmad-output/planning-artifacts/`, `_bmad-output/specs/spec-myfoodtracker/`, `_bmad-output/implementation-artifacts/`) — any elsewhere? | Yes; none elsewhere | Accepted default after full recursive inventory (70 files) |
| Repository / workspace — touch other repos or separate git history? | No (keep `_bmad-output/` inside `MyNotes`) | Single-repo monorepo (`MyNotes`) |
| Older / archived document versions (`prd-archive-MyFoodTracker-2026-08-08/`, `epics-archive-2026-09-06.md`, `implementation-readiness-report-2026-09-06.md`) and 24 earlier MyFoodTracker phase-1 story files + `epic-8-retro-2026-10-31.md` | Archive older docs to `_bmad-output/archive/`; archive superseded phase-1 stories & retro to `initiative-mynotes/archive-v6/` | Keeps `initiative-mynotes/tickets/` clean for the active MyNotes Epics 1–5 without losing any history |
| Fold unstarted stories? | N/A | All 11 current stories in `sprint-status.yaml` have `status: done` (none in-progress, in-review, or unstarted) |

## Target Layout & File Moves

All tracked files will move with `git mv` so git history follows each file.

### 1. Initiative & Documents (`_bmad-output/initiative-mynotes/`)
| Source (v6) | Destination (v7) | Notes |
|---|---|---|
| `planning-artifacts/prds/prd-MyFoodTracker-2026-10-31/` | `initiative-mynotes/prd-MyFoodTracker-2026-10-31/` | Main file `prd.md` → `prd-MyFoodTracker-2026-10-31.md` (with frontmatter); companions (`addendum.md`, `reconcile-design-vision.md`, `review-rubric.md`, `.memlog.md`) kept |
| `planning-artifacts/briefs/brief-MyFoodTracker-2026-08-02/` | `initiative-mynotes/brief-MyFoodTracker-2026-08-02/` | Main file `brief.md` → `brief-MyFoodTracker-2026-08-02.md` |
| `planning-artifacts/architecture/architecture-MyFoodTracker-2026-09-06/` | `initiative-mynotes/architecture-MyFoodTracker-2026-09-06/` | Main file `ARCHITECTURE-SPINE.md` → `architecture-MyFoodTracker-2026-09-06.md`; `reviews/` & `.memlog.md` kept |
| `planning-artifacts/ux-designs/ux-MyFoodTracker-2026-09-06/` | `initiative-mynotes/ux-MyFoodTracker-2026-09-06/` | Router `ux-MyFoodTracker-2026-09-06.md` added beside `DESIGN.md`, `EXPERIENCE.md`, reviews, `.memlog.md` |
| `planning-artifacts/DESIGN_VISION_AND_REFERENCES.md` | `initiative-mynotes/DESIGN_VISION_AND_REFERENCES/DESIGN_VISION_AND_REFERENCES.md` | Flat file moved into stem folder with frontmatter |
| `planning-artifacts/implementation-readiness-report-2026-11-14.md` | `initiative-mynotes/implementation-readiness-report-2026-11-14/implementation-readiness-report-2026-11-14.md` | Flat file moved into stem folder with frontmatter |
| `specs/spec-myfoodtracker/` | `initiative-mynotes/spec-myfoodtracker/` | Main file `SPEC.md` → `spec-myfoodtracker.md` (no `stories.yaml`); `glossary.md` & `.memlog.md` kept |
| `implementation-artifacts/deferred-work.md` | `initiative-mynotes/deferred-work.md` | Moved unchanged to initiative root |

### 2. Ticket Tree (`_bmad-output/initiative-mynotes/tickets/`)
- **Initiative envelope:** `initiative-mynotes/initiative-mynotes.md` (with Requirements `R1`–`R15` from `FR-1`–`FR-15`, Constraints, Done when, References, and open Epic 8 action item in Notes).
- **Initiative `tickets/tickets.toml`:** 5 epics in build order:
  1. `id = 1`, `slug = "epic-authentication-and-transition-performance-hardening"` (`status: done`, covers `[R15]`)
  2. `id = 2`, `slug = "epic-app-foundation-3-tab-navigation-and-preserved-nutrition-experience"` (`status: done`, covers `[R13, R14, R15]`)
  3. `id = 3`, `slug = "epic-month-calendar-view-and-daily-well-being-journaling"` (`status: done`, covers `[R1, R2, R3, R4, R5, R6, R7]`)
  4. `id = 4`, `slug = "epic-adaptive-period-prediction-and-cycle-settings"` (`status: done`, covers `[R2, R8, R9, R10]`)
  5. `id = 5`, `slug = "epic-historical-data-import-and-unified-offline-backup-restore"` (`status: done`, covers `[R11, R12]`)

#### Stories & Build Plans (11 entries — all `done`, all with recorded `baseline_revision`)
| Epic | Entry ID | v6 Key | Plan File (in epic `tickets/`) | Build Type | Status | Baseline Revision |
|---|---|---|---|---|---|---|
| 1 | `1` | `1-1-offload-pbkdf2-passcode-hashing-to-background-dispatcher` | `story-offload-pbkdf2-passcode-hashing-to-background-dispatcher-plan.md` | `refactor` | `done` | `6a544360aee7526c65cb2558f4d815968dcec442` |
| 2 | `1` | `2-1-non-destructive-room-database-v5-migration-and-warm-mynotes-theme` | `story-non-destructive-room-database-v5-migration-and-warm-mynotes-theme-plan.md` | `feature` | `done` | `29bab7c9e99eb0eb2625299dd748ec09bb399201` |
| 2 | `2` | `2-2-3-tab-bottom-navigation-architecture-and-preserved-nutrition-isolation` | `story-3-tab-bottom-navigation-architecture-and-preserved-nutrition-isolation-plan.md` | `feature` | `done` | `84c53f21f0d7b39476a3b4c5d8b4675efcc1d6c2` |
| 2 | `3` | `2-3-optional-passcode-lock-and-implicit-single-local-profile` | `story-optional-passcode-lock-and-implicit-single-local-profile-plan.md` | `feature` | `done` | `e7e7a94eba2ce5149d6121cee6b2e0e8d191f6b1` |
| 3 | `1` | `3-1-month-calendar-grid-and-navigation` | `story-month-calendar-grid-and-navigation-plan.md` | `feature` | `done` | `8e9267462785172996a3c9f1ecc7da9469394e7d` |
| 3 | `2` | `3-2-confirmed-period-pill-bars-and-category-status-dots-on-calendar` | `story-confirmed-period-pill-bars-and-category-status-dots-on-calendar-plan.md` | `feature` | `done` | `8e9267462785172996a3c9f1ecc7da9469394e7d` |
| 3 | `3` | `3-3-unified-daily-entry-sheet-period-flow-check-in-chips-and-freeform-journal` | `story-unified-daily-entry-sheet-period-flow-check-in-chips-and-freeform-journal-plan.md` | `feature` | `done` | `b212efd4f90c32c01e204c5d5aa5f512df7fd2fb` |
| 4 | `1` | `4-1-cycle-prediction-engine-and-projected-pill-bars-on-calendar` | `story-cycle-prediction-engine-and-projected-pill-bars-on-calendar-plan.md` | `feature` | `done` | `4a4d57eb66dc607173f7e3e946048b5a67e6eb6d` |
| 4 | `2` | `4-2-cycle-baseline-and-anomaly-inclusion-controls-in-settings` | `story-cycle-baseline-and-anomaly-inclusion-controls-in-settings-plan.md` | `feature` | `done` | `f3a6d97fd55481d85f8f7899a0606698febacf8e` |
| 5 | `1` | `5-1-historical-csv-json-data-import-with-atomic-validation-and-conflict-resolution` | `story-historical-csv-json-data-import-with-atomic-validation-and-conflict-resolution-plan.md` | `feature` | `done` | `3377a369a6c715e38bb8a422a8dfc455c58fdf74` |
| 5 | `2` | `5-2-unified-offline-database-backup-and-restore-v5-lockstep` | `story-unified-offline-database-backup-and-restore-v5-lockstep-plan.md` | `feature` | `done` | `ea25923a0f158df63d2e743ba28352b767a3c459` |

### 3. Archives & Backlog
- **`_bmad-output/archive/`:**
  - `prd-archive-MyFoodTracker-2026-08-08/` (unchanged)
  - `epics-archive-2026-09-06.md` (unchanged)
  - `implementation-readiness-report-2026-09-06.md` (unchanged)
- **`_bmad-output/initiative-mynotes/archive-v6/`:**
  - `epics.md` (unchanged)
  - `sprint-status.yaml` (unchanged)
  - 24 earlier phase-1 MyFoodTracker story files (`1-1-local-profile-...` through `8-4-settings-...`) + `epic-8-retro-2026-10-31.md` (unchanged)
- **`_bmad-output/backlog/`:** Created with `.gitkeep` (no loose standalone stories).

### 4. Files Left in Place
- `_bmad-output/project-context.md` — left in place per migration rules (`bmad-project-context` can absorb it into `AGENTS.md` later).

### 5. Configuration & Path Rewrites
- **`_bmad/custom/config.user.toml`:** Set `active_initiative = "initiative-mynotes"` under `[core]`.
- **`_bmad/custom/config.toml`:** Set `project_name = "MyNotes"` under `[core]` (overriding the legacy v6 `MyFoodTracker` value), and override `modules."core-tools".design_system = "_bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md"` so it follows the moved `DESIGN.md`.
- **Store path rewrites:** Update live references (`inputDocuments:`, `sources:`, `companions:`, References sections, prose links) in moved non-archived files to point at the new paths.
- **Outside store / `_bmad/`:** No references to `planning-artifacts` or `implementation-artifacts` found in the repository.
- **Git commits:** Commit current v7 setup state before moving files, then commit each migration step locally (never staging the backup, never pushing).

## Verification Checklist
1. **PASS** — Every file from v6 `planning-artifacts/`, `implementation-artifacts/`, and `specs/` is under `initiative-mynotes/` (including `archive-v6/`), `backlog/`, or `archive/`, except `project-context.md` which stays in place per migration rules.
2. **PASS** — Every moved document folder kept its v6 name and files, holds a main file named after the folder (`prd-MyFoodTracker-2026-10-31.md`, `brief-MyFoodTracker-2026-08-02.md`, `architecture-MyFoodTracker-2026-09-06.md`, `DESIGN_VISION_AND_REFERENCES.md`, `implementation-readiness-report-2026-11-14.md`, `spec-myfoodtracker.md`) or router (`ux-MyFoodTracker-2026-09-06.md`); `initiative-mynotes/`, `backlog/` (with `.gitkeep`), and `archive/` all exist.
3. **PASS** — Superseded dated versions (`prd-archive-MyFoodTracker-2026-08-08/`, `epics-archive-2026-09-06.md`, `implementation-readiness-report-2026-09-06.md`) archived to `_bmad-output/archive/` as approved.
4. **PASS** — `tickets.py status initiative-mynotes` exited 0 (`epics=5`, `tickets=11`, `problems=0`), matching the 11 stories in archived `sprint-status.yaml`.
5. **PASS** — All 11 stories have 1 `[[entry]]` and 1 `story-<slug>-plan.md` (with 4 shortened Windows-safe slugs under 260 chars: `story-room-v5-migration-and-warm-theme-plan.md`, `story-3-tab-nav-and-nutrition-isolation-plan.md`, `story-unified-daily-entry-sheet-plan.md`, `story-historical-csv-json-data-import-plan.md`), zero epic story files written, and `tickets.py find 2.1` resolves its joined plan cleanly.
6. **PASS** — Every plan has build `type` (`feature` or `refactor`), `status: done`, and its recorded `baseline_revision` (zero missing baselines).
7. **PASS** — Every epic `covers` maps to `initiative-mynotes.md` `R1`–`R15`, every entry `covers` maps to its epic's `R<n>`, and every FR (`FR-1`–`FR-15`) is covered.
8. **PASS** — No 6.13 pre-release `spec-<slug>/spec-<slug>.md` with `stories.yaml` or unmigrated pre-release spec folders remain; `spec-myfoodtracker/` moved as a canonical spec document folder.
9. **PASS** — Live references rewritten across 17 moved non-archived files; archived files and `project-context.md` left untouched.
10. **PASS** — `_bmad/custom/config.user.toml` sets `active_initiative = "initiative-mynotes"` and `_bmad/custom/config.toml` sets `project_name = "MyNotes"`; `resolve_config.py` confirms merged values.
11. **PASS** — `modules."core-tools".design_system` updated in `_bmad/custom/config.toml` to `_bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md`.
12. **PASS** — Store remains in `MyNotes` git repo with clean step-by-step commits and zero duplicate repo tracking.
13. **PASS** — `.v6-v7-migration-backup-20261207-2000/` holds `_bmad/` and all 70 `_bmad-output/` files, is gitignored (`*`), and is not in any commit.
14. **PASS** — This plan records all questions, answers, reasons, backup path, and checklist results.
