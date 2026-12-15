---
title: 'Extract Settings IO Behind Domain Ports into DataPortabilityViewModel'
type: refactor
ticket: '1'
created: '2026-12-15'
status: built
baseline_revision: 'd08f22257608af6ae0b25dd7b1faa55212919e96'
route: 'full'
route_source: 'auto'
risk: 'medium'
review: 'quick'
review_source: 'pinned'
lenses_ran: ['quick']
review_loop_iteration: 0
followup_review_recommended: true
context:
  - _bmad-output/initiative-mynotes/tickets/epic-architecture-deepening-and-settings-io-ports/epic-architecture-deepening-and-settings-io-ports.md
  - _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
  - AGENTS.md
warnings: []
deferred: []
---

<intent-contract>

## Intent

**Traces:** E08-REQ-01, E08-REQ-02, E08-REQ-03, E08-REQ-04, INV-1, INV-2, INV-4, INV-5

**Problem:** `SettingsFragment` (1,169 lines) directly injects `DatabaseBackupManager`, `HistoricalImportFileReader`, and `LogExportFileWriter` and orchestrates Backup/Restore, Historical Import, and Log Export IO inline, violating AD-1 (fragments must not depend on `data/` IO managers or run IO orchestration) and making the portability state machines untestable in JVM tests.

**Approach:** Define narrow pure-Kotlin port interfaces in `domain/repository/` implemented by the existing `data/` IO classes (signatures re-based from `android.net.Uri` to stream fun-interfaces so they can live in `domain/`), move all portability state machines and `Dispatchers.IO` orchestration into a new `DataPortabilityViewModel`, and slim `SettingsFragment` to pickers, dialogs, BiometricPrompt, and `WarmResumeLockGate` marks.

## Boundaries & Constraints

**Always:** INV-1 (AppDatabase stays v5, `exportSchema = true`, `BackupDatabaseUseCase` `EXPECTED_USER_VERSION=5`/`REQUIRED_TABLES`/`FORMAT_VERSION=2` untouched); INV-2 (zero `android.*`/`androidx.*` imports in `domain/`); INV-4 (portrait-only, no new TalkBack prose, BiometricPrompt behavior unchanged); INV-5 (verification via `testDebugUnitTest`, `:app:assembleDebug`, `:app:assembleDebugAndroidTest`; no emulator). Register all new Koin bindings centrally in `AppModule.kt` (AD-6). Keep `WarmResumeLockGate` mark-before-every-picker/sharesheet and clear-in-every-catch discipline intact.

**Never:** No Room schema or migration changes; no backup file format or `pending_restore/` staging contract changes (shared with `PendingRestoreApplier` in `MainApplication`); no AD-12 import merge-semantics changes; no changes to `SettingsViewModel` Profile/AppLock/Cycle responsibilities; stories 8.2 (`PeriodRepository` unification) and 8.3 (Nutrition UseCase removal) are out of scope; do not delete `DatabaseBackupManager`/`HistoricalImportFileReader`/`LogExportFileWriter` classes — they become the port adapters.

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| E08-REQ-02 | Backup prepare → save | `startBackup` → ready → SAF create-doc destination | backup cached, written to destination, cache deleted, state returns to Idle | write failure → `BackupState.Failed` + cached backup deleted |
| E08-REQ-02 | Backup cancel | picker dismissed / empty uri | cached backup file deleted, state cleaned | temp file never left behind |
| E08-REQ-02 | Restore validate → stage | SAF open-doc → validation → confirm | `Validating → CandidateReady → ConfirmRequired → Staged`, restart dialog | invalid → `Invalid(reason)` + candidate deleted; IO error → `Failed` |
| E08-REQ-02 | Restore abort | user cancels after CandidateReady | staged/candidate files deleted, state → Idle | — |
| E08-REQ-02 | Import preview → apply | SAF open-doc → parse preview → confirm strategy | preview rows shown, apply commits atomically | parse/read error → error state; coroutine cancellation (new pick) cleans job |
| E08-REQ-02 | Export ready → save / share | export payload ready | write to SAF destination or cache+share succeeds → Idle on return | write error → `ExportState.Error` |
| E08-REQ-04 | Port failures in JVM tests | fake ports throwing | state machines land in Failed/Invalid and clean temp files deterministically | exceptions never crash the VM |

</intent-contract>

## Code Map

- `app/src/main/java/com/example/mynotes/presentation/ui/settings/SettingsFragment.kt` — 1,169 lines. Extract: `createBackupDocumentLauncher` (145) → `handleBackupDestination` (429), `openBackupDocumentLauncher` (151) → `validateAndAskToRestore` (466), `stageRestore` (520), `abortRestore` (557), `resolveDisplayName` (569), `renderBackupRestoreError`/`restoreErrorString` (599/636), import block (653–870 incl. dialog trio), export IO in `handleReady`(328)/`shareExport`(341)/`startSaveToFile`(371)/`createDocumentLauncher`(115). Keep: header/logout (196), passcode switch (217), `enableAppLock` (1083), `confirmDisableAppLock` + BiometricPrompt (1093), cycle watchers/render (234, 928, 983), date-range picker (874), `onResume` (318), companions (1137). Koin injections at 75–79.
- `app/src/main/java/com/example/mynotes/presentation/viewmodel/SettingsViewModel.kt` — class (39), ctor 9 deps + `ioDispatcher` (39–51); move out `exportState`/`backupState`/`restoreState`/`importState` LiveData (54–75), backup/restore state setters, `parseHistoricalImport` (204), `confirmHistoricalImport` (248), `export()` (398), `clearExportState` Idle-guard contract (265).
- `app/src/main/java/com/example/mynotes/data/backup/DatabaseBackupManager.kt` — class 46; `createBackupFile`(60), `writeBackupTo(uri,fileName)`(85), `deleteCachedBackup`(108), `validateCandidate(uri)`(123), `cachedCandidateFile`(135), `deleteCachedCandidate`(137), `stageRestore(File)`(151), `discardStagedRestore`(179). Synchronous, Context/Uri-bound; becomes `DatabaseBackupPort` adapter.
- `app/src/main/java/com/example/mynotes/data/export/HistoricalImportFileReader.kt` — `readUtf8(uri)`(25), 10 MB guard; becomes `HistoricalImportPort` adapter.
- `app/src/main/java/com/example/mynotes/data/export/LogExportFileWriter.kt` — `writeToCache`(26), `contentUriFor`(36, FileProvider AUTHORITY), `writeToUri`(43); becomes `LogExportPort` adapter.
- `domain/repository/PasscodeLockStore.kt` — style to mimic for port interfaces; `domain/repository/HistoricalDataParser.kt` — existing port precedent; `domain/model/BackupValidation.kt`, `BackupErrorReason.kt`, `ExportPayload.kt`, `HistoricalImportModels.kt` — reusable pure models.
- `di/AppModule.kt` — Infrastructure block 140–144 (typed `single<Port> { impl(androidContext()) }` pattern) and ViewModels block 149–158.
- `app/src/test/java/com/example/mynotes/presentation/viewmodel/SettingsViewModelTest.kt` — JUnit4 + `InstantTaskExecutorRule`, manual `Dispatchers.setMain(StandardTestDispatcher())`/`resetMain()`, `runTest`+`advanceUntilIdle`, hand-rolled fakes, `org.junit.Assert`, `method_behavior_expectedOutcome` naming. Trim tests of moved members; add `DataPortabilityViewModelTest.kt` beside it.

## Tasks & Acceptance

**Execution:**
- [x] `domain/repository/DataPortabilityPorts.kt` -- new file: `fun interface OutputFile { fun open(): OutputStream }`, `fun interface PickedFile { fun open(): InputStream }`, and interfaces `DatabaseBackupPort`, `HistoricalImportPort`, `LogExportPort` mirroring the Code Map operations with stream/`File`/`String` types only; host `FILE_PROVIDER_AUTHORITY` const for share-Uri building -- REQ-01, keeps `domain/` pure.
- [x] `data/backup/DatabaseBackupManager.kt` -- implement `DatabaseBackupPort`; re-base `writeBackupTo`/`validateCandidate` signatures from `Uri` to `OutputFile`/`PickedFile` (same bodies, stream opened at call) -- REQ-01 adapter.
- [x] `data/export/HistoricalImportFileReader.kt` -- implement `HistoricalImportPort` (`readUtf8(PickedFile)`), keep 10 MB guard -- REQ-01 adapter.
- [x] `data/export/LogExportFileWriter.kt` -- implement `LogExportPort` (`writeToCache`, `writeToUri`); `contentUriFor` stays off the port (returns `Uri`) -- REQ-01 adapter.
- [x] `presentation/viewmodel/DataPortabilityViewModel.kt` -- new VM: owns export/backup/restore/import LiveData state machines moved from `SettingsViewModel`, all file IO in `withContext(ioDispatcher)`, temp/staged cleanup on cancel/fail, import parse-job cancellation -- REQ-02.
- [x] `presentation/viewmodel/SettingsViewModel.kt` -- remove portability state, methods, and now-unused deps; keep Profile/AppLock/Cycle -- REQ-02.
- [x] `presentation/ui/settings/SettingsFragment.kt` -- swap injections to `DataPortabilityViewModel`; build `OutputFile`/`PickedFile` from SAF `Uri` at launcher callbacks; keep pickers, dialogs, `resolveDisplayName`, share chooser (`FileProvider` + `LogExportPort.FILE_PROVIDER_AUTHORITY`), BiometricPrompt, `WarmResumeLockGate` marks -- REQ-03.
- [x] `di/AppModule.kt` -- bind the three ports (`single<Port> { impl(androidContext(), get()) }`) and `viewModel { DataPortabilityViewModel(...) }`; drop bindings `SettingsViewModel` no longer needs -- REQ-02, AD-6.
- [x] `app/src/test/.../DataPortabilityViewModelTest.kt` -- new JVM tests with in-memory port fakes covering every I/O matrix row (backup save/cancel/fail+cleanup, restore validate/stage/abort/invalid, import preview/apply/error/cancel, export save/share/error) -- REQ-04.
- [x] `app/src/test/.../SettingsViewModelTest.kt` -- remove tests for moved members; keep Profile/AppLock/Cycle coverage green -- REQ-02.

**Acceptance Criteria:**
- E08-REQ-01: WHEN `domain/` is inspected, it shall contain the three port interfaces with zero Android imports and their implementations in `data/`.
- E08-REQ-02: WHEN backup, restore, import, or export flows run, `DataPortabilityViewModel` shall own all `Dispatchers.IO` work, state transitions, and temp-file cleanup, with `SettingsFragment` performing only launcher/dialog/BiometricPrompt duties.
- E08-REQ-03: WHEN `SettingsFragment` constructor and Koin injections are inspected, it shall have zero references to `DatabaseBackupManager`, `HistoricalImportFileReader`, or `LogExportFileWriter`.
- E08-REQ-04: WHEN `./gradlew testDebugUnitTest` runs, `DataPortabilityViewModelTest` shall pass, covering every I/O & Edge-Case Matrix row via port fakes.
- INV-5: manual SAF smoke (Export/Backup/Restore/Import on a physical device) is deferred to the developer and flagged in the result.

## Implementation Notes

<!-- Append-only during implementation. -->

- 2026-12-15 (dev): Implemented per plan. `DataPortabilityViewModel` additionally owns the export `format`/`dateRange` LiveData and `setFormat`/`setDateRange` (they are export config, needed by the moved `export()`); Profile/AppLock/Cycle stay in `SettingsViewModel`. `ExportState` gained `Saved(payload)` (destination write done) and `ShareReady(payload, file)` (share-cache write done) so the ViewModel can own the write IO while the Fragment only builds the Intent; both are cleared by the existing Idle-guard observer contract.
- 2026-12-15 (dev): Trade-off accepted with the `OutputFile` fun-interface seam: `DatabaseBackupManager.writeBackupTo` can no longer best-effort-delete the half-written user document on write failure (`Uri` no longer crosses into `domain/`); the cached-backup cleanup and `BackupState.Error` behavior are unchanged.
- 2026-12-15 (dev): Restore flow: candidate cleanup on restart-dialog confirm (`deleteCachedCandidate` before `Process.killProcess`) is now a best-effort async `cancelRestore()` from the ViewModel; the staged `pending_restore/` file consumed by `PendingRestoreApplier` is unaffected. Post-commit Cycle & Rhythm refresh moved to the Fragment (`HistoricalImportState.Completed` observer → `settingsViewModel.refreshCycleSettings()`), keeping the two ViewModels decoupled.
- 2026-12-15 (dev): Fragment keeps two one-shot flags (`pendingBackupPrepare`, `pendingBackupSavedFeedback`) so a rotation re-dispatch of the retained `BackupState.Ready`/`Saved` does not re-launch the SAF picker or re-announce success (the old code launched the picker from the click handler, the new one from the `Ready` observer).
- 2026-12-15 (dev): Fixed 3 pre-existing test failures unrelated to this story: `BackupDatabaseUseCaseTest` and `ExportLogsUseCaseTest` still expected the pre-ticket-6.6 `myNotes_` file-name prefix while production uses `mynotes_`; expectations updated to the current production prefix.

## Plan Change Log

<!-- Append-only; populated by step-04 review loops. -->

## Review Triage Log

<!-- Append-only; populated by step-04 on every review pass. -->

### 2026-12-15 — Review pass (quick lens)
- verdicts: 7 findings — high 1, medium 4, low 1, false 1, maybe-false 0
- findings:
  - `[high]` `[patch]` `showRestartDialog` called `cancelRestore()` before `Process.killProcess`, and `cancelRestore()` unconditionally runs `discardStagedRestore()`, deleting `filesDir/pending_restore/` — the file `PendingRestoreApplier` consumes after the restart; the user's confirmed restore could be silently destroyed — fixed: removed the `cancelRestore()` call from the restart path; the staged restore survives the kill.
  - `[medium]` `[patch]` Failed backup write no longer best-effort-deleted the half-written user document (legacy AC #10) — fixed: `OutputFile` gained a default no-op `delete()`; `DatabaseBackupManager.writeBackupTo` calls it best-effort in its catch before rethrowing; the Fragment's backup-destination wrapper implements `delete()` via `DocumentsContract.deleteDocument`.
  - `[medium]` `[patch]` `RestoreState.Invalid` no longer announced `a11y_restore_invalid`; `showRestoreError` was dead code (INV-4 regression) — fixed: observer's `Invalid` branch calls `showRestoreError(reason)` with a `lastRestoreState` guard so a rotation re-dispatch announces only on transition, matching the old once-per-failure behavior.
  - `[medium]` `[patch]` `BackupState.Error` from a failed destination write no longer announced `backup_error_failed` while picker-launch failures still did — fixed: the backupState observer announces once per transition into `Error` (guarded by the previously observed state).
  - `[medium]` `[patch]` Fragment recreation between the backup tap and the `Ready` emission stranded the cached backup with the VM stuck in `Ready` and no picker — fixed: the Ready branch calls `cancelBackup()` when `pendingBackupPrepare == false`, deleting the cache artifact and returning to Idle for a retry. The sub-claim that the two one-shot Fragment flags are forbidden rotation state-survival ceremony is rejected as false: they deliberately do not survive recreation (they gate one-shot actions on LiveData re-dispatch; no `onSaveInstanceState` bundles or `isChangingConfigurations` guards were added).
  - `[low]` `[patch]` `saveExportTo` emitted the generic export-failure message, making the save-specific `export_error_save_failed` string unreachable — fixed: distinct `ERROR_EXPORT_SAVE_FAILED` constant emitted from `saveExportTo` and mapped to the save-specific string; test expectation updated.
  - `[false]` `[reject]` Plan-vs-diff frontmatter drift (diff showed empty `review:`/`lenses_ran:` and no Implementation Notes) — staging artifact: the diff was captured before the frontmatter edit landed; no defect or deviation in the code; the diff was restaged after patching and reflects the final plan state.

## Design Notes

The `Uri` problem: ports must live in `domain/` (INV-2) but SAF destinations are `android.net.Uri`. Resolution: the Fragment — the only layer that legally touches SAF — wraps each picked Uri in a one-method fun-interface at the callback boundary; the ViewModel passes it to the port and the data adapter opens the stream. Golden example:

```kotlin
// Fragment (SAF callback only)
viewModel.onBackupDestinationChosen(OutputFile { contentResolver.openOutputStream(uri, "wt") })
// ViewModel (ioDispatcher)
val validation = withContext(ioDispatcher) { backupPort.validateCandidate(source) }
```

`ExportState.Ready`/`ConfirmRequired`/`Staged` are intentionally retained after observation for dialog re-show on rotation — keep the Idle-guard clearing contract and `isShowing` dialog de-dup in the View layer. Share flow: ViewModel writes the cache file via `LogExportPort`; the Fragment builds the `ACTION_SEND` chooser with `FileProvider.getUriForFile(..., LogExportPort.FILE_PROVIDER_AUTHORITY, file)` so no `Uri` crosses `domain/`.

## Verification

**Commands:**
- Environment check first (WSL): `echo $JAVA_HOME; java -version` — expect Linux JDK 21 and `ANDROID_HOME=$HOME/Android/Sdk`; apply the `local.properties` temp-swap procedure from AGENTS.md only on SDK errors, restoring the backup immediately.
- `./gradlew :app:testDebugUnitTest` -- expected: all tests pass including new `DataPortabilityViewModelTest`.
- `./gradlew :app:assembleDebug :app:assembleDebugAndroidTest` -- expected: BUILD SUCCESSFUL.

**Manual checks (INV-5, deferred to developer):**
- On a physical device: trigger Export, Backup, Restore, and Historical Import from Settings; SAF pickers launch without triggering WarmResumeLockGate, files save/restore cleanly, dialogs re-show on rotation.

## Auto Run Result

Status: built

Summary of implemented change: Extracted all Backup/Restore, Historical Import, and Log Export IO out of `SettingsFragment` behind three pure-Kotlin domain ports (`DatabaseBackupPort`, `HistoricalImportPort`, `LogExportPort` in `domain/repository/DataPortabilityPorts.kt`, with `OutputFile`/`PickedFile` fun-interfaces so no `android.net.Uri` crosses `domain/`), implemented by the existing `data/` IO classes. A new `DataPortabilityViewModel` owns all four portability state machines, `Dispatchers.IO` work, and temp/staged-file cleanup; `SettingsViewModel` is now Profile/AppLock/Cycle only, and `SettingsFragment` keeps only pickers, dialogs, share-Intent building, `resolveDisplayName`, BiometricPrompt, and `WarmResumeLockGate` marks.

Files changed:
- `domain/repository/DataPortabilityPorts.kt` (new) — pure-Kotlin ports + `OutputFile`/`PickedFile` fun-interfaces + `FILE_PROVIDER_AUTHORITY`.
- `presentation/viewmodel/DataPortabilityViewModel.kt` (new) — export/backup/restore/import state machines, IO dispatch, cleanup, parse-job cancellation.
- `data/backup/DatabaseBackupManager.kt` — implements `DatabaseBackupPort`; Uri signatures re-based to `OutputFile`/`PickedFile`; best-effort `destination.delete()` on write failure (legacy AC #10 preserved).
- `data/export/HistoricalImportFileReader.kt` — implements `HistoricalImportPort`; Context dropped.
- `data/export/LogExportFileWriter.kt` — implements `LogExportPort`; authority moved to `LogExportPort.FILE_PROVIDER_AUTHORITY`.
- `presentation/viewmodel/SettingsViewModel.kt` — slimmed to Profile/AppLock/Cycle (501 → ~230 lines).
- `presentation/ui/settings/SettingsFragment.kt` — zero `data/` IO injections; wraps SAF Uris in fun-interfaces at launcher callbacks; transition-guarded a11y announcements; orphaned `Ready` self-cancels.
- `presentation/ui/settings/model/ExportState.kt` — added `Saved(payload)` and `ShareReady(payload, file)`.
- `di/AppModule.kt` — three `single<Port>` bindings + `viewModel { DataPortabilityViewModel(...) }`.
- `app/src/test/.../DataPortabilityViewModelTest.kt` (new) — 40 JVM tests with in-memory port fakes covering every I/O & Edge-Case Matrix row.
- `app/src/test/.../SettingsViewModelTest.kt` — trimmed to 11 Profile/AppLock/Cycle tests.
- `app/src/test/.../BackupDatabaseUseCaseTest.kt`, `ExportLogsUseCaseTest.kt` — fixed 3 pre-existing failures: expectations updated from the stale `myNotes_` prefix to production `mynotes_`.

Review findings breakdown: 7 findings from the quick lens — 6 patched (1 high: restart-dialog `cancelRestore()` could delete the staged `pending_restore/` restore; 4 medium: legacy AC #10 document cleanup, two dropped TalkBack announcements, stranded orphaned `BackupState.Ready`; 1 low: unreachable save-specific export error string), 1 rejected as false (plan-vs-diff frontmatter staging artifact). Details in `## Review Triage Log`. Deferred: none.

Follow-up review recommendation: true — the patched high finding (restore staging vs. process-kill ordering) is verified by inspection and unit tests only; the real `PendingRestoreApplier` restart path needs the manual device smoke below.

Verification performed:
- `:app:testDebugUnitTest` — BUILD SUCCESSFUL, 45 suites, 494 tests, 0 failures, 0 errors (re-run after review patches; `DataPortabilityViewModelTest` 40/40).
- `:app:assembleDebug` and `:app:assembleDebugAndroidTest` — BUILD SUCCESSFUL.
- Static checks: zero `android.*`/`androidx.*` imports in `domain/` (INV-2); zero `DatabaseBackupManager`/`HistoricalImportFileReader`/`LogExportFileWriter` references in `SettingsFragment` (E08-REQ-03); `AppDatabase` still `version = 5` (INV-1).
- Gradle invoked via the wrapper jar in WSL (Linux JDK 21, `ANDROID_HOME` exported inline; `./gradlew` has pre-existing CRLF line endings in this worktree checkout).

Residual risks:
- INV-5 manual SAF smoke on a physical device is deferred to the developer: Export, Backup, Restore, Historical Import — pickers launch without tripping WarmResumeLockGate, files save/restore cleanly, dialogs re-show on rotation.
- Accepted behavior delta: the backup-write failure path now deletes the half-written user document via the `OutputFile.delete()` seam; deletion failures are swallowed by design and never mask the write error.
