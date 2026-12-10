---
title: 'Rename Project Package & Active Paths to MyNotes'
type: chore
ticket: 6
created: '2026-12-10'
status: built
baseline_revision: 'c94a26a3148fca75ba50b5751952098a7d216c10'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
followup_review_recommended: false
context:
  - docs/codebase-simplification-plan.md
  - AGENTS.md
warnings: []
deferred: []
---

<intent-contract>

## Intent

**Traces:** E06-REQ-13, E06-REQ-14, INV-1, INV-3, INV-4

**Problem:** The codebase still carries the legacy `com.example.myfoodtracker` package, source directories, Gradle coordinates, Room schema export directories, and active documentation paths, while the product is MyNotes.

**Approach:** One mechanical rename of `com.example.myfoodtracker` -> `com.example.mynotes` (and slash-form path equivalents) across `app/src/`, `app/schemas/` directory names, Gradle `namespace`/`applicationId`, `rootProject.name`, and active docs (`AGENTS.md`, `docs/`, active `initiative-mynotes` spec docs, `tools/seed`), followed by full Gradle verification.

## Boundaries & Constraints

**Always:**
- INV-1: `AppDatabase` stays at `version = 5`, `exportSchema = true`; `BackupDatabaseUseCase.EXPECTED_USER_VERSION`/`REQUIRED_TABLES` unchanged.
- INV-3: `AppModule.kt` stays the sole Koin module with `BundledSQLiteDriver()` on `FoodCatalogDatabase`.
- INV-4: verify only via `testDebugUnitTest`, `:app:assembleDebug`, `:app:assembleDebugAndroidTest`; no emulator.
- Use `git mv` for directory and file moves so history follows the rename.

**Never:**
- Never edit the contents of `app/schemas/**/4.json`, `5.json`, `1.json` (they contain no package strings; only their parent directories are renamed).
- Never touch archived documents under `_bmad-output/archive/` and `_bmad-output/initiative-mynotes/archive-v6/`.
- Never write to ticket `.md` files (past story/plan files keep their historical `com.example.myfoodtracker` references; they are run records, not active docs).
- Never touch review artifacts (`reviews/`, `review-passcode-nav.md`, `.memlog.md`), `tickets.toml`, or other epics' historical ticket plan files.
- Never change user-facing `app_name` ("MyFoodTracker") in `strings.xml` — display naming is a product decision outside REQ-13/14.
- Do not bump the schema version or add migrations.

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| E06-REQ-13 | Package rename | All 220 `app/src` Kotlin/XML files referencing `com.example.myfoodtracker` | Every reference resolves to `com.example.mynotes`; source dirs moved to `app/src/{main,test,androidTest}/java/com/example/mynotes` | Rename is atomic string replace; no partial renames |
| E06-REQ-13 | Gradle coords | `app/build.gradle.kts` `namespace`/`applicationId`, `settings.gradle.kts` `rootProject.name` | `namespace`/`applicationId` = `com.example.mynotes`; `rootProject.name` = `MyNotes` | APK gets new package ID; old installs remain side-by-side (documented impact note) |
| E06-REQ-13 | Schema dirs | `app/schemas/com.example.myfoodtracker.data.db.{AppDatabase,FoodCatalogDatabase}/` | Renamed to `com.example.mynotes.data.db.*` with JSON contents byte-identical | Room KSP re-export on build must produce identical `identityHash` |
| E06-REQ-13 | Manifest/nav FQCNs | `AndroidManifest.xml`, `res/navigation/nav_graph.xml` fully-qualified class names | Resolve to `com.example.mynotes.*` classes | Build fails loudly on any missed reference |
| E06-REQ-14 | Active doc paths | `AGENTS.md`, `docs/codebase-simplification-plan.md`, active `initiative-mynotes` spec docs (`architecture-*.md`, `initiative-mynotes.md`, `spec-myfoodtracker.md`, `deferred-work.md`), `tools/seed/*` | Package/path strings updated to `mynotes`; archive untouched | `grep` audit: zero `com.example.myfoodtracker` in active code/docs; archive diff empty |

</intent-contract>

## Code Map

All source paths relative to `app/src/` (package root `com/example/myfoodtracker` under `java/`):

- `app/src/main/java/com/example/myfoodtracker/` -- main source tree; `git mv` to `.../mynotes/`
- `app/src/test/java/com/example/myfoodtracker/` -- JVM test tree; `git mv` to `.../mynotes/`
- `app/src/androidTest/java/com/example/myfoodtracker/` -- instrumented test tree; `git mv` to `.../mynotes/`
- 220 files under `app/src/` contain `com.example.myfoodtracker` (Kotlin package/imports, `AndroidManifest.xml`, `res/navigation/nav_graph.xml` FQCNs) -- mechanical string replace after the directory moves
- `app/build.gradle.kts:8,16` -- `namespace` and `applicationId`
- `settings.gradle.kts:25` -- `rootProject.name = "MyFoodTracker"` -> `"MyNotes"`
- `app/schemas/com.example.myfoodtracker.data.db.AppDatabase/{4,5}.json`, `app/schemas/com.example.myfoodtracker.data.db.FoodCatalogDatabase/1.json` -- rename parent dirs only; JSONs verified to contain no `com.example` strings
- `AGENTS.md:72-73` -- DI-root and Main-DB paths
- `docs/codebase-simplification-plan.md:11,176` -- package paths in guardrails and phase notes
- `_bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md` (2 hits), `initiative-mynotes.md` (1), `spec-myfoodtracker/spec-myfoodtracker.md` (1), `deferred-work.md` (4) -- active spec docs
- `tools/seed/build_food_catalog_db.py:129`, `tools/seed/README.md:106` -- schema path the seed tool writes/reads
- Room schema export target follows `namespace`, so the build re-exports under the new dirs automatically
- `strings.xml` `app_name` stays "MyFoodTracker" (out of scope)

## Tasks & Acceptance

**Execution:**
- [x] `app/src/{main,test,androidTest}/java/com/example/myfoodtracker` -- `git mv` each tree to `com/example/mynotes` -- preserve history
- [x] `app/schemas/` -- `git mv` both `com.example.myfoodtracker.data.db.*` dirs to `com.example.mynotes.data.db.*` without touching JSON contents -- Room KSP/MigrationTestHelper alignment
- [x] `app/src/**/*.{kt,xml}` -- replace `com.example.myfoodtracker` with `com.example.mynotes` in all 220 files -- package/imports/FQCNs
- [x] `app/build.gradle.kts` -- set `namespace` and `applicationId` to `com.example.mynotes` -- Gradle coords
- [x] `settings.gradle.kts` -- `rootProject.name = "MyNotes"` -- project rename
- [x] `AGENTS.md`, `docs/codebase-simplification-plan.md`, the 4 active `initiative-mynotes` spec docs, `tools/seed/*` -- replace `com.example.myfoodtracker` / `com/example/myfoodtracker` with `mynotes` equivalents -- REQ-14
- [x] Full-repo audit -- grep for residual `myfoodtracker` package references outside archives/tickets/review artifacts; fix stragglers in active code/docs -- completeness

**Acceptance Criteria:**
- E06-REQ-13: WHEN `./gradlew testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` runs, THEN all three return BUILD SUCCESSFUL with zero `com.example.myfoodtracker` references in `app/src/` or `app/build.gradle.kts`.
- E06-REQ-14: WHEN active docs and archive are diffed, THEN active docs point at `mynotes` paths and archived files are byte-untouched.
- INV-1: WHEN the build re-exports schemas, THEN `AppDatabase` remains `version = 5` with unchanged `identityHash` values in the renamed JSONs.

## Implementation Notes

- Implemented by a full-route coding subagent; parent re-verified. 234 files changed: 220 `app/src` string replacements, 3 source-tree `git mv`s, 2 schema-dir `git mv`s (JSONs 100% similarity renames), `app/build.gradle.kts` namespace/applicationId, `settings.gradle.kts` rootProject.name, and the active doc updates from the Code Map.
- Parent re-run: `testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` BUILD SUCCESSFUL (469 tests, 0 failures, 0 errors, 0 skipped via JUnit XML); grep audit over `app/src`, `app/build.gradle.kts`, `settings.gradle.kts`, `AGENTS.md`, `docs/`, `tools/` found zero `com.example.myfoodtracker` matches; archive and schema-JSON contents byte-untouched (`git status` on archive paths empty; schema entries are pure `R` renames).
- Matrix test audit: rows are rename-integrity scenarios, not behavioral branches; each is covered by the build/grep/diff evidence above (469-test suite passed; zero-residual grep; archive diff empty; schema identityHashes unchanged). No test edits needed.
- Judgment call recorded during implementation: `deferred-work.md`'s `myfoodtracker_*` hits are SQLite table names in shipped backup files (behavioral identifiers, not package paths) and were left unchanged; `initiative-mynotes.md` and `spec-myfoodtracker.md` contained no package-path strings and needed no edit.
- Working-tree note: the rewrite left `app/src` and touched docs with LF line endings (previously CRLF in the worktree); committed blobs are LF-normalized by autocrlf either way, so the committed diff is the symmetric 1020/1020 package-line replacement. The tracked `gradlew` keeps CRLF (unmodified); builds from WSL need the temporary LF-copy workaround the subagent used and this parent reproduced via a temp file that was deleted afterwards.
- Correction (review finding): the line-ending claim above is wrong. 17 baseline blobs (at `c94a26a`) were CRLF, and the rewrite had converted them to LF, adding ~3,112 lines of pure line-ending churn to the committed diff (raw `app/src` numstat 4121/4121 vs 1009/1009 with `--ignore-cr-at-eol`). Fix applied: CRLF restored on exactly those 17 working-tree files (rebuilt byte-for-byte from their baseline blobs + the package rename; no other content bytes changed), then staged with `git -c core.autocrlf=false add` so the committed blobs keep CRLF and match baseline. Verified: `git diff -M --cached --numstat c94a26a -- app/src` now totals 1009/1009 (content-level package-line replacement only), and `strings.xml` (content unchanged) no longer appears in the staged diff at all.
- Impact note carried from the story: new `applicationId` installs side-by-side with existing `com.example.myfoodtracker` installs; SAF backup/restore migrates local data. On-device checks remain developer-run manual steps per INV-4.

### 2026-12-10 — Review pass
- verdicts: 2 findings — high 0, medium 1, low 1, false 0, maybe-false 0
- findings:
  - `[medium]` `[patch]` 17 baseline blobs (16 kt files + `strings.xml`) were CRLF at `c94a26a`; the rewrite converted them to LF, carrying ~3,112 lines of pure line-ending churn into the committed diff (raw app/src numstat 4121/4121 vs 1009/1009 content-level) and polluting blame on those files — verified by reading baseline blobs (`git show c94a26a:<path>` contains CRLF) and numstat comparison. Fix applied: rebuilt the 17 files byte-identically from baseline + package replacement with CRLF endings, staged with `git -c core.autocrlf=false add` so blobs match baseline; staged app/src churn now 1009/1009 and `strings.xml` drops out of the diff entirely. Implementation Notes corrected.
  - `[low]` `[reject]` `DeleteRecipeUseCase.kt`, `GetRecipesUseCase.kt`, `RestoreMealEntryUseCase.kt` (8-line files) pair only below git's default 50% rename threshold, so `git log --follow` will not trace them past this commit despite `git mv` being used — verified via `git diff -M --summary` (delete+create at default threshold, pairing at `-M30%`). Rejected: git records no rename metadata (detection is purely content-based), so no direct correction exists; the content change is already the minimal mandated one, and tracing history of three 8-line files is an everyday-unlikely need.

## Auto Run Result

- Status: built
- Summary of implemented change: Mechanical rename of the legacy `com.example.myfoodtracker` package to `com.example.mynotes` — all three `app/src` source trees moved via `git mv`, 220 files' package/import/FQCN strings replaced (content-level 1009/1009 lines), both `app/schemas/` directories renamed with JSON contents byte-untouched, Gradle `namespace`/`applicationId` set to `com.example.mynotes`, `rootProject.name` to `MyNotes`, and active docs (`AGENTS.md`, `docs/codebase-simplification-plan.md`, architecture spec, `tools/seed/*`) path-synced; archives, ticket run records, review artifacts, user-facing `app_name`, and backup SQLite table names deliberately untouched per plan boundaries.
- Files changed:
  - Moved: `app/src/{main,test,androidTest}/java/com/example/myfoodtracker/` -> `.../mynotes/` (history-following renames; three 8-line usecase files pair only below git's default rename threshold, see triage log)
  - Renamed: `app/schemas/com.example.myfoodtracker.data.db.{AppDatabase,FoodCatalogDatabase}/` -> `com.example.mynotes.data.db.*` (4.json, 5.json, 1.json byte-identical)
  - Modified (220): all Kotlin/XML under `app/src` referencing the old package, incl. `AndroidManifest.xml` fileprovider authority and `res/navigation/nav_graph.xml` FQCNs
  - Gradle: `app/build.gradle.kts` (namespace, applicationId), `settings.gradle.kts` (rootProject.name "MyNotes")
  - Docs/tooling: `AGENTS.md`, `docs/codebase-simplification-plan.md`, `architecture-MyFoodTracker-2026-09-06.md`, `tools/seed/build_food_catalog_db.py`, `tools/seed/README.md`
  - Plan file: `plan-6-6-rename-package-and-active-paths-to-mynotes.md` (this file)
- Review findings breakdown: quick lens reported 2 findings — 1 patched (medium: CRLF churn in 17 baseline-CRLF blobs; endings restored and staged without filter conversion, notes corrected), 1 rejected as low/false-equivalent (3 tiny files pair only below git's default rename threshold; no content-level fix exists). Nothing deferred.
- Follow-up review recommendation: false — the single patched entry was medium; no high findings.
- Verification performed: `./gradlew testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` BUILD SUCCESSFUL (469 tests, 0 failures, 0 errors, 0 skipped per JUnit XML; both APKs); merged manifest carries `com.example.mynotes`; grep audit over `app/src`, `app/build.gradle.kts`, `settings.gradle.kts`, `AGENTS.md`, `docs/`, `tools/` found zero `com.example.myfoodtracker` references; archive and schema-JSON contents byte-untouched. Re-run by the parent after the review patch: BUILD SUCCESSFUL, 469/0/0/0, churn fix confirmed (staged app/src 1009/1009). No emulator launched (INV-4).
- Residual risks: per AGENTS.md/INV-4 the on-device checks remain developer-run manual steps — notably that the new `applicationId` installs side-by-side with existing `com.example.myfoodtracker` installs (SAF backup/restore migrates local data), and `connectedDebugAndroidTest` on a physical Android 15+ device. The worktree's tracked `gradlew` has CRLF endings and fails directly in WSL (AGENTS.md WSL environment expected); use a temporary LF copy for WSL builds.

## Plan Change Log

## Review Triage Log

## Design Notes

The rename is purely mechanical: `git mv` the trees first, then a single string replacement (`com.example.myfoodtracker` -> `com.example.mynotes`; slash-form for path strings) across `app/src` and the listed active docs. No behavioral edits ride along. The one judgment call is doc scope: past ticket plan/story files, review artifacts, and `tickets.toml` keep legacy paths because they are immutable run records; the story's "active documents" clause covers `AGENTS.md`, `docs/`, active specs, and tooling only.

## Verification

**Commands:**
- `./gradlew testDebugUnitTest` -- expected: BUILD SUCCESSFUL, 0 failures (469 tests baseline)
- `./gradlew :app:assembleDebug :app:assembleDebugAndroidTest` -- expected: BUILD SUCCESSFUL, both APKs
- `grep -r "com.example.myfoodtracker" app/src app/build.gradle.kts` -- expected: no matches
- `git diff --stat c94a26a -- _bmad-output/archive/ _bmad-output/initiative-mynotes/archive-v6/ app/schemas/**/*.json` -- expected: empty
- `grep -rln "com.example.myfoodtracker" AGENTS.md docs/ _bmad-output/initiative-mynotes/ --exclude-dir=archive-v6` filtered to active spec docs -- expected: only ticket/review run records remain

**Manual checks (if no CLI):**
- Per INV-4/AGENTS.md: no emulator; physical-device checks (side-by-side install behavior of the new applicationId) are developer-run manual steps.
