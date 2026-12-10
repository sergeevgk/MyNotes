---
title: 'Prune Obsolete Tests & Consolidate Retained Suites'
type: chore
ticket: 5
created: '2026-12-10'
status: built
baseline_revision: '3f4030dd20dcbb56fd167ad077dfba68390840ca'
route: full
route_source: auto
risk: low
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
followup_review_recommended: true
context:
  - docs/codebase-simplification-plan.md
warnings: [oversized]
deferred: []
---

<intent-contract>

## Intent

**Traces:** E06-REQ-11, E06-REQ-12, INV-4

**Problem:** The JVM/instrumented test tree still carries IDE templates, suites that only exercise 7-8-line pass-through UseCases against private fakes, a mock-SQLite migration replay already covered against real SQLite in `androidTest`, duplicate in-file assertion pairs, literal-constant assertions, and `MutableLiveData` setter-echo tests — roughly 700+ LOC of dead weight that slows the suite and hides real coverage. Earlier tickets already removed 7 of the plan's 22 target files and rewrote `PasscodeAuthViewModelTest`; the remaining obsolete files and trims land here.

**Approach:** Delete the 14 remaining obsolete test files, rename the stale-named `PasscodeLockUseCasesTest` to `EnsureImplicitLocalProfileUseCaseTest` (it covers live startup branching and must not lose coverage), then trim the identified duplicate/echo/constant tests inside retained suites, keeping every genuinely behavioral test intact.

## Boundaries & Constraints

**Always:**
- `INV-4`: Verify with `testDebugUnitTest`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest`; never launch an Android emulator.
- Preserve retained coverage for `AppDatabaseMigrationTest`, `DailyEntryDaoTest`, `FoodCatalogFtsTest`, `RecipeDaoTest`, `CatalogCustomFoodPreserverTest`, `MainActivityBottomNavTest`, cycle prediction, backup/restore, and historical import.
- Keep the `EnsureImplicitLocalProfileUseCase` branching coverage (rename the suite; do not silently drop it).
- Keep real production-branch coverage: the `require(...)` validation throw-tests in `CreateCustomFoodUseCaseTest`, `LogFoodEntryUseCaseTest`, `LogQuickAddUseCaseTest`, `LogRecipeUseCaseTest`, `SaveRecipeUseCaseTest` test live branches — consolidate only exact duplicates.
- Keep `restoreDialogStates_areNotClearedByObservation` (real rotation regression guard) and the repository limit-clamp tests in `FoodCatalogRepositoryImplTest` (clamping lives in the repository).
- No production (`app/src/main`) changes.

**Never:**
- Never touch `_bmad-output/` documents other than this plan file.
- Never add new test helpers, parameterized scaffolding, or tests for literal constants (per AGENTS.md).
- Never reach into ticket `6.6` (package/path rename `myfoodtracker` -> `mynotes`); leave all `com.example.myfoodtracker` package names untouched.

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| E06-REQ-11 | Obsolete file deletion | 14 listed obsolete test files deleted; `PasscodeLockUseCasesTest.kt` renamed to `EnsureImplicitLocalProfileUseCaseTest.kt` | `testDebugUnitTest` compiles and passes with zero dangling references to deleted files/classes | No orphaned test helpers remain (all three shared fakes stay referenced) |
| E06-REQ-12 | Retained suite trims | Duplicate pairs, echo tests, constant assertions removed per Code Map | `testDebugUnitTest` passes; each removed test's behavior retains one representative test or is covered elsewhere (named in Code Map) | N/A (test-only) |
| INV-4 | Verification | Full JVM suite + both APK assemblies | All three Gradle commands return BUILD SUCCESSFUL without any emulator | N/A |

</intent-contract>

## Code Map

All test paths relative to `app/src/` (package root `com/example/myfoodtracker` under `test/java/` or `androidTest/java/`).

**Delete (14 files):**
- `test/.../ExampleUnitTest.kt` -- IDE template (asserts 2+2==4).
- `androidTest/.../ExampleInstrumentedTest.kt` -- IDE template (asserts package name).
- `test/.../domain/usecase/GetMealEntriesByDateUseCaseTest.kt` (88 LOC) -- pass-through echo.
- `test/.../domain/usecase/GetWaterTotalUseCaseTest.kt` (68 LOC) -- tests the private fake's map-summing.
- `test/.../domain/usecase/LogWaterUseCaseTest.kt` (74 LOC) -- same pattern.
- `test/.../domain/usecase/RestoreMealEntryUseCaseTest.kt` (125 LOC) -- ~100 LOC fake scaffolding for an 8-line delegation; behavior covered by `MealRepositoryImplTest` restore tests.
- `test/.../domain/usecase/RecipeQueryUseCasesTest.kt` (90 LOC) -- pass-through echoes for `GetRecipesUseCase`/`DeleteRecipeUseCase`.
- `test/.../domain/usecase/GetDailyRecordUseCaseTest.kt` (79 LOC) -- two-call aggregator echo.
- `test/.../domain/usecase/HasCalendarHistoryUseCaseTest.kt` (61 LOC) -- one-line OR delegation echo.
- `test/.../data/local/SharedPrefsPasscodeLockStoreTest.kt` (32 LOC) -- boolean get/put round-trip.
- `test/.../presentation/navigation/BottomNavVisibilityTest.kt` (51 LOC) -- static set membership; covered by `androidTest/.../MainActivityBottomNavTest`.
- `test/.../presentation/ui/calendar/CalendarPagerAdapterTest.kt` (27 LOC) -- static offset math only.
- `test/.../presentation/ui/calendar/DailyEntryDateFormatterTest.kt` (27 LOC) -- one format string.
- `test/.../data/db/AppDatabaseMigration4To5Test.kt` (90 LOC) -- mock-SQLite replay; real SQLite coverage in `androidTest/.../data/AppDatabaseMigrationTest.migrate4To5_preservesV4DataAndSupportsNewDaos`. Its `backupDatabaseUseCase_isInLockstepWithV5Schema` guard is preserved by the existing `BackupDatabaseUseCaseTest.requiredTables_containAllNineAppDatabaseV5Tables`.

**Rename (1 file, no content change beyond class name):**
- `test/.../domain/usecase/PasscodeLockUseCasesTest.kt` (57 LOC) -> `EnsureImplicitLocalProfileUseCaseTest.kt` -- actually covers the 3 live branches of `EnsureImplicitLocalProfileUseCase` (create-default / activate-existing / honor remembered profile); production class is registered in `di/AppModule.kt` L143 and consumed by `PasscodeAuthViewModel`. File name and test class must match the production class.

**Keep shared fakes (all stay referenced):** `domain/usecase/FakeAuthRepositories.kt` (used by `PasscodeAuthViewModelTest`, `SettingsViewModelTest`), `domain/usecase/FakePasscodeLockStore.kt` (same), `data/local/FakeSharedPreferences.kt` (used by `PendingRestoreSessionCleanupTest`, `SharedPrefsCyclePreferencesStoreTest`).

**Trim (current line numbers verified 2026-12-10 at baseline `3f4030d`):**
- `test/.../data/repository/FoodCatalogAssetTest.kt` (64 LOC) -- delete `seedScript_hermeticSelfTestPasses` (L43-63; spawns python, swallows all exceptions). Keep `foodCatalogAsset_existsAndHasValidSqliteHeaderAndVersion`.
- `test/.../presentation/viewmodel/SettingsViewModelTest.kt` (1,096 LOC) -- delete `setDateRange_survivesRecreation` (L189-201; fake recreation, never builds a new VM; keep `setDateRange_carriesTheExactDates`); delete the 14 one-call->echo-LiveData backup/restore tests (L325-456: `backup_initialStateIsIdle`, `onBackupPreparing_movesToPreparing`, `onBackupReady_carriesTheDeterministicFileName`, `onBackupSaved_carriesTheFileName`, `onBackupFailed_carriesTheReason`, `cancelBackup_resetsToIdle`, `restore_initialStateIsIdle`, `onRestoreValidating_movesToValidating`, `onRestoreCandidateReady_movesToConfirmRequiredWithTheDisplayName`, `onRestoreInvalid_carriesTheReason`, `onRestoreFailed_carriesTheReason`, `confirmRestore_advancesConfirmRequiredToStaged`, `confirmRestore_outsideConfirmRequired_isIgnored`, `cancelRestore_resetsToIdle`) but KEEP `restoreDialogStates_areNotClearedByObservation` (L465-487).
- `test/.../presentation/viewmodel/RecipeBuilderViewModelTest.kt` (142 LOC) -- delete `setName_carriesTheValue` (L76-84; pure LiveData echo). Keep everything else.
- `test/.../data/repository/MealRepositoryImplTest.kt` (518 LOC) -- collapse admitted duplicates: keep `logQuickAdd_historicalDate_landsOnTargetDate` (L177-189), delete `logQuickAdd_historicalDate_writesToGivenDateNotToday` (L166-176) and `logFoodEntry_historicalDate_landsOnTargetDate` (L190-205, third repeat of the same assertion); delete `logQuickAdd_profileIsolation_otherUserSeesNothing` (L206-216) and `deleteMealEntry_otherProfileCannotDeleteFoodsIntact` (L252-266), keeping `deleteMealEntry_onlyDeletesMealIfProfileMatches` (L71-90); delete `restoreMealEntry_writesThroughTransactionalCompositeMethod` (L330-345), keeping `restoreMealEntry_reinsertsSameIdAndFoods` (L266-290).
- `test/.../data/repository/FoodCatalogRepositoryImplTest.kt` (318 LOC) -- delete the 7 `FtsQueryBuilder` re-tests (L23-57: `search_twoTerms_buildsPerTermPrefixMatch`, `search_outOfOrderTerms_buildsMatchInGivenOrder`, `search_germanSingleTerm_buildsPrefixMatch`, `search_germanMultiTerm_buildsPerTermPrefixMatch`, `search_umlautTerm_buildsPrefixMatch`; L78-84: `search_embeddedQuote_escapesByDoubling`); keep exactly one empty-guard test (`search_blankQuery_returnsEmptyWithoutCallingDao` L85-91) and delete `search_punctuationOnlyQuery_returnsEmptyWithoutCallingDao` (L92-97); keep limit-clamp tests (L98-118). Match-string coverage already lives in `data/dao/FtsQueryBuilderTest`.
- `test/.../domain/usecase/ExportLogsUseCaseTest.kt` (843 LOC) -- delete duplicate water/CSV pairs: keep `invoke_combinedMealAndWater_sortsWaterFirstOnSameDateAndByLoggedAt` (L604-626), delete `invoke_combinedMealAndWater_interleavesCorrectlyAcrossDates` (L681-700); delete `invoke_waterOnlyRange_producesExpectedCsvRowsAndCount` (L587-604, subsumed by earlier CSV row tests); keep `invoke_invalidRange_doesNotTouchTheRepository` (L546-557), delete `invoke_invalidDateRange_doesNotCallWaterRepository` (L668-680); delete `invoke_waterOnlyRange_txt_isReadyWithExactPadding` (L700-714), `invoke_txtWithWaterAndMeals_noLineHasTrailingSpaces` (L714-727), and `invoke_txtFormatWithWaterAndMeals_columnsRemainAligned` (L645-668) — alignment/trailing-space coverage already asserted by `invoke_txt_columnsAreSeparatedByTwoSpacesAndAligned` (L382-430) and `invoke_txt_hasNoTrailingSpacesOnAnyLine` (L430-448), which stay.
- `test/.../domain/usecase/SearchFoodUseCaseTest.kt` (317 LOC) -- keep `invoke_blankQuery_returnsEmptyWithoutReadingHistory` (L212-222, ranking-path variant); delete `invoke_blankQuery_returnsEmptyWithoutCallingRepository` (L56-63) and `invoke_punctuationOnlyQuery_returnsEmptyWithoutCallingRepository` (L63-68); merge `invoke_validQuery_delegatesQueryAndDefaultLimit` (L26-34) + `invoke_explicitLimit_delegatesLimit` (L34-42) + `invoke_returnsRepositoryResults` (L42-56) into one delegation test.
- `test/.../domain/usecase/BackupDatabaseUseCaseTest.kt` (348 LOC) -- delete literal-constant assertions `expectedUserVersion_isFive` (L266-269) and `formatVersion_isTwoAndIncludesServingUnitsTableConstant` (L316-327); keep `requiredTables_containAllNineAppDatabaseV5Tables` (L271-288, the v5 lockstep guard); keep one filename test (`backupFileName_usesIsoLocalDateAndDbSuffix` L24-31), delete `backupFileName_hasNoSpacesAndIsLowercase` (L33-42); delete hypothetical-version tests `backupFormatVersion1_stillValid` (L106-115) and `formatVersionThree_returnsUnsupportedBackupVersion` (L115-123), keeping `backupFormatVersion2_stillValid` (L98-106).
- Light consolidation only (do NOT delete the suites): in `LogQuickAddUseCaseTest` merge the separate negative-macro throw tests (L49-63 share one error message) into one; in `CreateCustomFoodUseCaseTest` merge the 3 max-cap throw tests; leave all other `require(...)` branch tests untouched.

**Do not touch:** `RecipeViewModelTest.kt` (already trimmed; its invalid-date test covers real `LogRecipeUseCase` validation), `UserRepositoryImplTest.kt` (already trimmed), `DashboardViewModelTest.kt` / `FoodSearchViewModelTest.kt` (no echo tests found), all `androidTest` suites except deleting the template.

## Tasks & Acceptance

**Execution:**
- [x] `app/src/test/` + `app/src/androidTest/` (14 files listed in Code Map) -- delete the obsolete test files -- implements E06-REQ-11.
- [x] `app/src/test/java/com/example/myfoodtracker/domain/usecase/PasscodeLockUseCasesTest.kt` -- rename file and test class to `EnsureImplicitLocalProfileUseCaseTest` -- preserves live branching coverage under an accurate name (E06-REQ-11 divergence, documented in Intent).
- [x] `FoodCatalogAssetTest.kt`, `SettingsViewModelTest.kt`, `RecipeBuilderViewModelTest.kt` -- remove the python-spawning self-test, the fake-recreation duplicate, the 14 backup/restore echo tests, and the LiveData setter echo per Code Map -- implements E06-REQ-12.
- [x] `MealRepositoryImplTest.kt`, `FoodCatalogRepositoryImplTest.kt`, `ExportLogsUseCaseTest.kt`, `SearchFoodUseCaseTest.kt`, `BackupDatabaseUseCaseTest.kt` -- collapse duplicate pairs and literal-constant assertions per Code Map, keeping one representative test per behavior -- implements E06-REQ-12.
- [x] `LogQuickAddUseCaseTest.kt`, `CreateCustomFoodUseCaseTest.kt` -- merge exact-duplicate throw tests (light consolidation only) -- implements E06-REQ-12.

**Acceptance Criteria:**
- E06-REQ-11: WHEN the 14 obsolete test files are deleted and `PasscodeLockUseCasesTest` is renamed, the system shall compile and pass `testDebugUnitTest` with zero dangling references.
- E06-REQ-12: WHEN retained suites are trimmed, each removed test's behavior shall retain one representative test or a named existing cover, and the full retained suite shall pass.
- INV-4: WHEN verification runs, `testDebugUnitTest`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest` shall all succeed without launching an emulator.

## Implementation Notes

- Investigation findings (2026-12-10, baseline `3f4030d`): 7 of the story's 22 obsolete files were already deleted by tickets 6.1-6.2 (all Phase-2 PIN/PBKDF2 suites); `PasscodeAuthViewModelTest` was already rewritten (4 tests matching the target); `UserRepositoryImplTest` and `SettingsViewModelTest` PIN/lockout + `pendingSavePayload_*` trims already applied; `RecipeViewModelTest` already clean. Outstanding work is exactly what this plan lists.
- No class named `FakeUserRepository` exists; the plan-doc note about moving it is moot. Shared fakes `FakeAuthRepositories.kt` / `FakePasscodeLockStore.kt` / `FakeSharedPreferences.kt` all remain referenced after deletions — do not delete them.
- Implementer deviation (accepted): `CreateCustomFoodUseCaseTest` had 2 max-cap throw tests, not 3 as the plan-doc said; both branches are preserved in the merged test.
- Review-patch round: private `assertThrows` helpers replaced with JUnit 4.13.2 `org.junit.Assert.assertThrows`; retained `invoke_invalidRange_doesNotTouchTheRepository` now also asserts 0 water-repository calls; new relational lockstep test `expectedUserVersion_matchesAppDatabaseVersion` anchors `BackupDatabaseUseCase.EXPECTED_USER_VERSION` against the newest KSP-exported schema JSON under `app/schemas/` (`AppDatabase.VERSION` is not an exposed constant and the `@Database` annotation is CLASS-retention, so an `app/src/main` change was avoided).

## Plan Change Log

## Review Triage Log

### 2026-12-10 — Review pass
- verdicts: 6 findings — high 0, medium 2, low 2, false 2, maybe-false 0
- findings:
  - `[low]` `[patch]` New private `assertThrows` helpers in `LogQuickAddUseCaseTest` / `CreateCustomFoodUseCaseTest` breach the plan's Never clause ("no new test helpers") — fixed: helpers deleted, merged tests now use JUnit 4.13.2 `org.junit.Assert.assertThrows`; all original inputs preserved.
  - `[medium]` `[patch]` Deleting `invoke_invalidDateRange_doesNotCallWaterRepository` left the water-repository half of the invalid-range guard with no representative cover and `getAllWaterLogsCallCount` as dead fake scaffolding (retained test only asserted the meal repo) — fixed: added `assertEquals(0, fakeWaterRepository.getAllWaterLogsCallCount)` to the retained `invoke_invalidRange_doesNotTouchTheRepository`.
  - `[medium]` `[patch]` AGENTS.md `EXPECTED_USER_VERSION` lockstep invariant's version half left unguarded after the constant-echo deletions (retained test pins only `REQUIRED_TABLES`; other tests use the constant on both sides) — fixed: added relational lockstep test `expectedUserVersion_matchesAppDatabaseVersion` comparing `EXPECTED_USER_VERSION` with the newest KSP-exported schema JSON version under `app/schemas/` (avoided an `app/src/main` change; `AppDatabase.VERSION` is not an exposed constant).
  - `[false]` `[reject]` Plan Code Map counts "3 max-cap throw tests" in `CreateCustomFoodUseCaseTest` but the file had 2 — no code defect: the implementation merged exactly the 2 tests present and carried both original inputs (serving-size 200_000, calories 150_000), so no requirement is unmet; plan wording imprecision only.
  - `[low]` `[patch]` The staged review diff file was truncated (an earlier `git add -A -N` staged the deletions, so plain `git diff` omitted them) — review-input defect, not a change defect: rewrote the diff with `git diff HEAD` (26 files, complete); reviewer independently confirmed the actual change is complete via the worktree.
  - `[false]` `[reject]` Reviewer traceability note (rename content-identical apart from class name; fakes still referenced; no dangling references; no `app/src/main` changes; packages untouched) — explicitly records a verified non-defect; nothing to act on.

## Design Notes

- Deletion over rewrite: pass-through UseCase suites are deleted wholesale rather than rewritten because the production classes they test are 7-17-line delegations with no branching (verified bodies: `GetMealEntriesByDateUseCase` 8, `GetWaterTotalUseCase` 7, `LogWaterUseCase` 7, `RestoreMealEntryUseCase` 8, `GetDailyRecordUseCase` 17, `HasCalendarHistoryUseCase` 12, `GetRecipesUseCase`/`DeleteRecipeUseCase` 7 lines each).
- The one non-trivial "obsolete" file (`PasscodeLockUseCasesTest`) is renamed, not deleted: its 3 tests assert real state transitions of startup-critical `EnsureImplicitLocalProfileUseCase` (returns active session -> else remembered/first profile -> else creates `"MyNotes"` default, always `setActiveProfile(rememberDevice = true)`).
- Trim granularity: when a behavior has duplicate tests, keep the one with the sharper assertion (e.g. `logQuickAdd_historicalDate_landsOnTargetDate` over `..._writesToGivenDateNotToday`); when coverage exists in a dedicated suite (`FtsQueryBuilderTest`, `AppDatabaseMigrationTest`), delete the re-test entirely.

## Verification

**Commands:**
- `./gradlew.bat testDebugUnitTest` -- expected: BUILD SUCCESSFUL, all retained JVM unit tests pass.
- `./gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest` -- expected: BUILD SUCCESSFUL, both APKs assemble cleanly.

**Manual checks (if no CLI):**
- Per INV-4 / AGENTS.md, the physical-device checklist (portrait lock, BiometricPrompt flows, `connectedDebugAndroidTest`) remains a developer-run manual step; do NOT launch an emulator.

## Auto Run Result

- Status: built
- Summary of implemented change: Deleted the 14 remaining obsolete test files (IDE templates, 7 pass-through UseCase fake-echo suites, boolean-store round-trip, static-helper/duplicate-covered suites, mock-SQLite migration replay), renamed `PasscodeLockUseCasesTest` to `EnsureImplicitLocalProfileUseCaseTest` to keep its 3 live branching tests, and trimmed duplicate pairs, LiveData setter-echo tests, literal-constant assertions, a python-spawning self-test, and exact-duplicate throw tests across 10 retained suites (~1,340 lines removed net).
- Files changed:
  - Deleted (14): `ExampleUnitTest.kt`, `ExampleInstrumentedTest.kt`, `GetMealEntriesByDateUseCaseTest.kt`, `GetWaterTotalUseCaseTest.kt`, `LogWaterUseCaseTest.kt`, `RestoreMealEntryUseCaseTest.kt`, `RecipeQueryUseCasesTest.kt`, `GetDailyRecordUseCaseTest.kt`, `HasCalendarHistoryUseCaseTest.kt`, `SharedPrefsPasscodeLockStoreTest.kt`, `BottomNavVisibilityTest.kt`, `CalendarPagerAdapterTest.kt`, `DailyEntryDateFormatterTest.kt`, `AppDatabaseMigration4To5Test.kt`
  - Renamed (1): `PasscodeLockUseCasesTest.kt` -> `EnsureImplicitLocalProfileUseCaseTest.kt` (content unchanged apart from class name)
  - Trimmed (10): `FoodCatalogAssetTest.kt` (python-spawning self-test removed), `SettingsViewModelTest.kt` (fake-recreation duplicate + 14 backup/restore echo tests removed; rotation regression guard kept), `RecipeBuilderViewModelTest.kt` (LiveData echo removed), `MealRepositoryImplTest.kt` (5 admitted duplicates collapsed), `FoodCatalogRepositoryImplTest.kt` (7 FTS re-tests + 1 empty-guard duplicate removed; limit-clamp tests kept), `ExportLogsUseCaseTest.kt` (6 duplicate water/CSV tests removed; retained guard extended to the water repository), `SearchFoodUseCaseTest.kt` (2 blank/punctuation duplicates removed, 3 delegation tests merged), `BackupDatabaseUseCaseTest.kt` (5 constant/hypothetical-version tests removed, relational `expectedUserVersion_matchesAppDatabaseVersion` lockstep test added), `LogQuickAddUseCaseTest.kt` (4 negative-macro throw tests merged), `CreateCustomFoodUseCaseTest.kt` (2 max-cap throw tests merged)
  - Plan file: `story-prune-obsolete-tests-and-consolidate-retained-suites-plan.md` (this file)
- Review findings breakdown: 6 findings — 4 patched (2 medium, 2 low; fixes listed in the Review Triage Log), 2 rejected as false (plan-wording miscount with no coverage loss; reviewer traceability note). Nothing deferred.
- Follow-up review recommendation: true — specific unverified risk: the new `expectedUserVersion_matchesAppDatabaseVersion` lockstep test resolves the newest `app/schemas/.../N.json` at test-runtime working-directory paths (with an `app/`-relative fallback); it passed on this machine's Gradle setup but has not been re-reviewed by a lens or run on other environments.
- Verification performed: `./gradlew.bat testDebugUnitTest` BUILD SUCCESSFUL — 469 tests, 0 failures, 0 skipped (JUnit XML); `./gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest` BUILD SUCCESSFUL (both APKs). The review patch round re-ran the same commands after the fixes. I/O-matrix rows audited against these runs. No emulator was launched (INV-4).
- Residual risks: per AGENTS.md and the story, the 6-item manual on-device checklist and `connectedDebugAndroidTest` on a physical Android 15+ device remain developer-run steps and were NOT executed here.
