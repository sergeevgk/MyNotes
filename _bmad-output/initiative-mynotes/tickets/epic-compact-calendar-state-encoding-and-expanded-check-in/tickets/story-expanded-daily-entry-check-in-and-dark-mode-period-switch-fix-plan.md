---
title: 'Expanded Daily Entry Check-In & Dark-Mode Period Switch Fix'
type: feature
ticket: '1'
created: '2026-12-11'
status: built
baseline_revision: '51741356bbce1b322268ef268732ed7a76611312'
route: full
route_source: auto
risk: low
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md
  - _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md
  - _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E07-REQ-01, E07-REQ-02, E07-REQ-03, E07-REQ-04, E07-REQ-05, E07-REQ-06, E07-REQ-07, INV-1, INV-2, INV-3, INV-4

**Problem:** In `DailyEntryBottomSheet`, the dark-theme period switch track and thumb share the same `#332E29` (`border_hairline`) color when unchecked and become invisible against the `#2B2723` (`surface_subtle`) card. Additionally, the check-in form mixes sleep into the Energy section, lacks the `Swinging` mood option, and has an incomplete symptom set without a separate `Digestive system` category.

**Approach:** Add explicit high-contrast track, thumb, and track-outline selectors for `switch_period_active` across light and dark themes, simplify the Energy section to single-select `High energy` / `Low energy` while preserving legacy `sleepQuality` values in storage, add the `Swinging` mood chip, and expand symptoms into separate `Physical symptoms` (9 chips) and `Digestive system` (7 chips) sections persisted together in `DailyEntry.symptoms` on Room v5.

## Boundaries & Constraints

**Always:**
- **INV-1 (Room v5 Schema Compatibility):** Keep `AppDatabase` at `version = 5` with `exportSchema = true` and `BackupDatabaseUseCase.EXPECTED_USER_VERSION = 5` unchanged; do not add a migration or drop `sleepQuality`.
- **INV-2 (Pure Kotlin Domain):** Keep `domain/` free of `android.*` and `androidx.*` imports.
- **INV-3 (Portrait-Only & Frozen TalkBack):** Target portrait only; add zero custom TalkBack formatters or `announceForAccessibility` calls.
- **INV-4 (No Automated Emulator Runs):** Verify with `testDebugUnitTest`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest`; defer dark-mode visual verification to manual device testing.
- Preserve existing persisted keys (`pleasant`, `neutral`, `unpleasant`, `well_rested`, `poor`, `high`, `low`, `cramps`, `backache`, `bloating`, `headache`, `tender_breasts`) for DB and CSV/JSON import compatibility.

**Never:**
- Never alter Period Flow chips (`Spotting`, `Light`, `Medium`, `Heavy`), `GetCalendarMonthUseCase`, or `HistoricalImportParser`.
- Never implement compact calendar height, traffic-light dots, `Feel good` negative-symptom exclusion in `CalendarDaySummary`, or the inline day summary panel (covered by ticket `7.2`).
- Never add double-tap guards on synchronous Room writes or redundant input re-validation across layers.

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| E07-REQ-01 | Dark-mode switch contrast | Dark theme; `switch_period_active` unchecked and checked | Track, track outline, and thumb are visibly distinct from each other and from `card_period_section` in both states | No error expected |
| E07-REQ-02 | Energy single-select toggle | Tap `High energy`, then `Low energy`, then `Low energy` again | `energyLevel` transitions `"high"` → `"low"` → `null`; only one chip stays checked | No error expected |
| E07-REQ-03 | Legacy `sleepQuality` preservation | Load `DailyEntry(sleepQuality = "well_rested")`, edit mood/energy/symptoms, commit | Saved `DailyEntry.sleepQuality` remains `"well_rested"` untouched | No error expected |
| E07-REQ-04 | Swinging mood persistence | Select `Swinging` mood, commit, reload date | Persists `"swinging"` in `DailyEntry.mood` and re-hydrates `chip_mood_swinging` checked | No error expected |
| E07-REQ-05 / E07-REQ-06 / E07-REQ-07 | Combined symptom persistence | Select chips across both `Physical symptoms` and `Digestive system` (plus pre-existing custom imported symptom) and commit | All selected keys persist together in `DailyEntry.symptoms` with existing keys (`cramps`, `backache`, `bloating`, `headache`, `tender_breasts`) and unknown imported keys preserved | No error expected |

</frozen-after-approval>

## Code Map

- `app/src/main/java/com/example/mynotes/domain/model/DailyRecord.kt` -- `DailyEntryOptions` (L11–27); add `MOOD_SWINGING` and 11 new symptom key constants while keeping all existing keys unchanged.
- `app/src/main/res/values/colors.xml` & `app/src/main/res/values-night/colors.xml` -- Light/dark palette; `border_hairline` (`#332E29`) currently collides with `MaterialSwitch` default `colorOutline` thumb/outline on `surface_subtle` (`#2B2723`).
- `app/src/main/res/color/selector_period_switch_track.xml` -- Existing track tint selector for `switch_period_active`; pair with new `selector_period_switch_thumb.xml` and `selector_period_switch_track_decoration.xml`.
- `app/src/main/res/values/strings.xml` -- Daily entry section headers and chip labels (L287–315).
- `app/src/main/res/layout/fragment_daily_entry_bottom_sheet.xml` -- `switch_period_active` (L105–110), `chip_group_mood` (L219–272), `chip_group_energy_sleep` (L285–352), `chip_group_symptoms` (L365–447); reuse existing `@color/selector_chip_{mood,wellness,symptom}_{bg,stroke}` selectors and `@dimen/daily_entry_*` dimens.
- `app/src/main/java/com/example/mynotes/presentation/ui/calendar/DailyEntryBottomSheet.kt` -- `attachInputListeners` (L121–190) and `renderState` (L192–256) with `isUpdatingFromState` guard.
- `app/src/main/java/com/example/mynotes/presentation/viewmodel/DailyEntryViewModel.kt` -- Key-agnostic `toggleMood`, `toggleEnergyLevel`, `toggleSymptom`, and `commitChangesIfNeeded`; keep `sleepQuality` field intact (do not drop it from `DailyEntryUiState` or `SaveDailyRecordUseCase`).
- `app/src/test/java/com/example/mynotes/presentation/viewmodel/DailyEntryViewModelTest.kt` -- Existing JVM tests (L1–268); add unit tests covering I/O matrix cases.

## Tasks & Acceptance

**Execution:**
- [x] `app/src/main/java/com/example/mynotes/domain/model/DailyRecord.kt` -- Add `MOOD_SWINGING = "swinging"` and new snake_case symptom constants (`SYMPTOM_ACNE = "acne"`, `SYMPTOM_FATIGUE = "fatigue"`, `SYMPTOM_INSOMNIA = "insomnia"`, `SYMPTOM_SPOTTING = "spotting"`, `SYMPTOM_FEEL_GOOD = "feel_good"`, `SYMPTOM_NAUSEA = "nausea"`, `SYMPTOM_CONSTIPATION = "constipation"`, `SYMPTOM_DIARRHEA = "diarrhea"`, `SYMPTOM_GAS = "gas"`, `SYMPTOM_STOMACH_PAIN = "stomach_pain"`, `SYMPTOM_REFLUX = "reflux"`) -- Pure Kotlin constants for E07-REQ-04/05/06/07 without renaming existing keys.
- [x] `app/src/main/res/color/selector_period_switch_track.xml` + new `selector_period_switch_thumb.xml` and `selector_period_switch_track_decoration.xml` (plus color tokens in `values/colors.xml` and `values-night/colors.xml` if needed) -- Define explicit checked/unchecked track, thumb, and outline colors with clear contrast in dark and light themes -- Fixes E07-REQ-01 where dark-mode unchecked track/outline/thumb all resolve to `#332E29`.
- [x] `app/src/main/res/values/strings.xml` -- Update `daily_entry_section_energy_sleep` to `"Energy"`, `daily_entry_section_symptoms` to `"Physical symptoms"`, `symptom_cramps` to `"Abdominal cramps"`, `symptom_backache` to `"Low back pain"`; add `daily_entry_section_digestive` (`"Digestive system"`), `mood_swinging` (`"Swinging"`), and the 11 new symptom labels -- Provides exact UI labels for E07-REQ-02/04/05/06.
- [x] `app/src/main/res/layout/fragment_daily_entry_bottom_sheet.xml` -- Wire `app:thumbTint` and `app:trackDecorationTint` on `switch_period_active`; add `chip_mood_swinging` to `chip_group_mood`; remove the two sleep chips and set `app:singleSelection="true"` on the energy `ChipGroup`; update `chip_group_symptoms` to the 9 Physical symptoms (moving Bloating out); add the `Digestive system` header and `chip_group_digestive` with its 7 chips styled with existing symptom chip selectors -- Delivers layout changes for E07-REQ-01/02/04/05/06.
- [x] `app/src/main/java/com/example/mynotes/presentation/ui/calendar/DailyEntryBottomSheet.kt` -- Wire `chipMoodSwinging`, remove sleep chip listeners/hydration, and map all 9 Physical + 7 Digestive symptom chips to `viewModel.toggleSymptom(...)` and `renderState` hydration (using a concise chip-to-key list to avoid repetitive listener boilerplate) -- Connects UI controls to `DailyEntryViewModel` for E07-REQ-02/04/05/06/07.
- [x] `app/src/test/java/com/example/mynotes/presentation/viewmodel/DailyEntryViewModelTest.kt` -- Add JVM unit tests for `Swinging` mood toggle/persist, `High energy` / `Low energy` single-select toggle, legacy `sleepQuality` preservation on re-save, and combined Physical + Digestive symptom persistence with existing keys -- Verifies E07-REQ-02/03/04/05/06/07.

**Acceptance Criteria:**
- E07-REQ-01: WHEN `DailyEntryBottomSheet` is opened in dark theme, the period-active switch track, outline, and thumb shall remain visibly distinguishable in both unchecked and checked states.
- E07-REQ-02: WHEN `DailyEntryBottomSheet` is displayed, the energy section header shall read `Energy` and show only single-select `High energy` and `Low energy` chips.
- E07-REQ-03: IF a stored `DailyEntry` has a non-null legacy `sleepQuality`, THEN saving edits from `DailyEntryViewModel` shall preserve `sleepQuality` unchanged with zero schema changes.
- E07-REQ-04: WHEN `Swinging` is selected in Mood and saved, `DailyEntry.mood` shall persist `"swinging"` and re-hydrate checked on reload.
- E07-REQ-05 / E07-REQ-06 / E07-REQ-07: WHEN chips are selected across `Physical symptoms` (9 options) and `Digestive system` (7 options) and saved, both sections shall render separately and persist all selected keys together in `DailyEntry.symptoms` on Room v5.

## Implementation Notes

- Implemented all 6 tasks in `DailyRecord.kt`, `selector_period_switch_{track,thumb,track_decoration}.xml`, `strings.xml`, `fragment_daily_entry_bottom_sheet.xml`, `DailyEntryBottomSheet.kt`, and `DailyEntryViewModelTest.kt`.
- Verified `DailyEntryViewModelTest` (15/15 passing, including 4 new tests covering the I/O matrix), `:app:assembleDebug`, and `:app:assembleDebugAndroidTest`. Full `testDebugUnitTest` run had 8 pre-existing, unrelated failures in `BackupDatabaseUseCaseTest` (1), `ExportLogsUseCaseTest` (2), and `SettingsViewModelTest` (5) from earlier `mynotes` rename filename-prefix assertions.
- Room schema stays at v5 with zero migrations. Manual dark-theme on-device visual check remains required per INV-4.

## Plan Change Log

## Review Triage Log

- **Pass 1 (`quick` lens):** `high: 0, medium: 0, low: 0, false: 0, maybe-false: 0` — No findings; all requirements (E07-REQ-01..07), invariants (INV-1..4), boundaries, and `AGENTS.md` rules verified against the diff and surrounding codebase.

## Design Notes

- **Switch dark-mode palette:** In night mode, `card_period_section` is `#2B2723` (`surface_subtle`) when unchecked and `#4A2530` (`period_predicted`) when checked. Use distinct unchecked track (`#211E1B` `surface_raised`), unchecked track outline (`#A69E95` `ink_secondary`), and unchecked thumb (`#F3EFEA` `ink_primary` or `#A69E95` `ink_secondary`), and checked track (`#D9536F` `period_confirmed`) with checked thumb (`#FFFFFF` via a shared color token or `surface_raised` in light / `ink_primary` in dark) and transparent checked outline so the switch reads clearly in both themes.
- **Chip wiring consolidation:** With 16 symptom chips across two `ChipGroup`s, map them via a `List<Pair<Chip, String>>` helper in `DailyEntryBottomSheet` for both `attachInputListeners` and `renderState` rather than repeating 16 copy-pasted click listeners and `isChecked` assignments.
- **Legacy `sleepQuality`:** Keep `DailyEntryOptions.SLEEP_WELL_RESTED` and `SLEEP_TIRED` and `DailyEntryViewModel.toggleSleepQuality` (or keep `sleepQuality` in `DailyEntryUiState`) untouched so existing tests and stored records remain 100% compatible.

## Verification

**Commands:**
- `.\gradlew.bat testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` (in `c:\Users\Xenae\Documents\source\repos\AndroidStudioProjects\MyNotes`) -- expected: exit code 0, all unit tests pass, debug & androidTest APKs assemble cleanly.

**Manual checks (if no CLI):**
- Physical device dark-theme check: open `DailyEntryBottomSheet` in dark mode, toggle the Period switch OFF and ON to confirm track/outline/thumb contrast, and verify `Energy` (2 chips), `Mood` (4 chips including `Swinging`), `Physical symptoms` (9 chips), and `Digestive system` (7 chips) render cleanly and persist across dismiss/reopen.
