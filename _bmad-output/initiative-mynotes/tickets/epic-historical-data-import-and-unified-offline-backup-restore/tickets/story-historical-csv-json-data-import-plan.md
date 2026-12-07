---
ticket: 1
status: done
type: feature
baseline_revision: 3377a369a6c715e38bb8a422a8dfc455c58fdf74
---

# Story 5.1: Historical CSV/JSON Data Import with Atomic Validation & Conflict Resolution

Status: done

<!-- Note: Validation is optional. Run validate-create-story for quality check before dev-story. -->

## Story

As a MyNotes user,
I want to import my multi-year period and note history from a local CSV or JSON file with a clear preview and safe conflict handling,
so that I can migrate years of personal records without manual re-entry or risking partial/corrupted data.

## Acceptance Criteria

1. **Given** the user taps `Import Historical Data` in `Settings & Data` (`SettingsFragment`)
   **When** the Android SAF `OpenDocument` picker launches
   **Then** `warmResumeLockGate.markExternalPickerLaunched()` is called before launching (exempting the picker from warm-resume passcode lock, with `clearExternalPickerExemption()` on launch failure), accepting CSV and JSON MIME types (`text/csv`, `text/comma-separated-values`, `application/csv`, `application/json`, `text/plain`, `application/octet-stream`), and cancelling the picker (`uri == null`) returns silently to `Settings & Data` with zero DB writes and no error displayed.
2. **When** the user selects a local UTF-8 CSV or JSON file
   **Then** file reading and `HistoricalImportParser` parsing/validation execute off the main thread (`Dispatchers.IO`), stripping any leading UTF-8 BOM (`\uFEFF`) and supporting:
   - **RFC 4180 CSV** (`date,record_type,flow_intensity,symptoms,note`, also accepting `intensity` alias and optional `mood`, `energy_level`, `sleep_quality` columns; quoted fields, escaped `""`, embedded commas/newlines, `\r\n`/`\n`/`\r` endings, semicolon-separated `symptoms`), where `record_type` is one of `period_start`, `period_ongoing`, `period_end`, `note` (case-insensitive) and `flow_intensity` defaults to `MEDIUM` on period rows when blank (`SPOTTING`, `LIGHT`, `MEDIUM`, `HEAVY`).
   - **JSON Array** (`[...]`), supporting both the nested `period` object shape (`{ "date": "2023-01-15", "period": { "active": true, "flow": "MEDIUM" }, "mood": "pleasant", "energy_level": "high", "sleep_quality": "well_rested", "symptoms": ["cramps"], "note": "..." }`) and the flat `record_type` + `flow_intensity` shape.
   - **Range expansion (`AD-12`)**: paired `period_start` в†’ `period_end` ranges (without explicit `period_ongoing` rows) expand into daily `PeriodLog` rows (`MEDIUM` default flow for filled gap days, preserving explicit flow on `period_start`, `period_ongoing`, and `period_end` rows; an intervening new `period_start` closes the prior open start without bridging across cycles).
3. **And** if any row/entry has a malformed ISO-8601 `YYYY-MM-DD` date, invalid `record_type`, invalid `flow_intensity`, missing required CSV header columns, malformed CSV/JSON syntax, 0 valid records, or an I/O read error, the import aborts atomically with **zero DB writes** and displays an inline `{colors.danger}` (`@color/danger`) error in the Historical Data Import card (with TalkBack announcement) including the exact 1-based line number where applicable (e.g., `"Import stopped: invalid date format on line 42."` or `"No valid records found in file."`).
4. **And** when the file is valid, the **Historical Import Summary Dialog** (`{rounded.lg}` `16dp`, `{colors.surface-raised}`, `{spacing.5}` `24dp` padding) displays the file's display name (never a raw URI/path), tabular counts (`fontFeatureSettings="tnum"`, e.g., `"Found 38 cycles and 142 notes (2023вЂ“2026). Import to device?"`, using `PredictCyclesUseCase` span reconstruction for cycle count), and `[Cancel]` / `[Confirm Import]` (`@color/period_confirmed`) actions, surviving screen rotation via retained ViewModel state.
5. **And** when imported dates overlap existing `daily_entries` or `period_logs` rows (`conflictingDateCount > 0`), the dialog displays a conflict notice with an explicit conflict strategy choice between **`[Merge Non-Empty]`** (default) and **`[Overwrite Existing]`** before committing:
   - **`Merge Non-Empty` (`AD-12`)**: for `daily_entries`, append differing non-empty `freeformNote` values (newline-separated), union `symptoms` (case-insensitive deduplication), and keep existing non-null `mood`/`energyLevel`/`sleepQuality`; for `period_logs`, keep the existing row untouched on date conflict.
   - **`Overwrite Existing`**: replace existing `daily_entries` rows and update existing `period_logs` rows for imported dates (preserving unaffected dates).
6. **And** tapping `[Confirm Import]` commits all resolved `daily_entries` and `period_logs` changes in a single atomic Room `@Transaction` (`AD-12`) off the main thread (`Dispatchers.IO`), refreshes `SettingsViewModel.refreshCycleSettings()` so Cycle & Rhythm status and anomaly toggles update immediately, shows calm confirmation feedback (`"Imported X cycles and Y notes."`), and ensures returning to `Calendar / Notes` (`CalendarFragment`) immediately renders the imported period pill bars, category status dots, and recalculated rolling-average predictions.
7. **And** all existing Settings & Data flows (Active Profile, Passcode Lock, Cycle & Rhythm baseline/anomalies, Nutrition Log Export, Database Backup & Restore) continue working with zero regression, and JVM unit tests in `testDebugUnitTest` cover CSV/JSON parsing, RFC 4180 multi-line notes, `period_start -> period_end` range expansion, exact line-number validation errors, empty/I/O failures, merge vs. overwrite conflict resolution, and `SettingsViewModel` state machine transitions.

## Tasks / Subtasks

- [x] Task 1: Domain Models, Parser Interface & Atomic DAO/Repository Support (AC: #2, #3, #5, #6)
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/model/HistoricalImportModels.kt` (pure Kotlin, zero Android/Room/`org.json` imports per `AD-1`):
    - `enum class ImportConflictStrategy { MERGE_NON_EMPTY, OVERWRITE_EXISTING }`
    - `data class ParsedHistoricalImport(val dailyEntries: List<DailyEntry>, val periodLogs: List<PeriodLog>)`
    - `data class HistoricalImportSummary(val cycleCount: Int, val noteCount: Int, val startYear: Int, val endYear: Int, val conflictingDateCount: Int)`
    - `data class HistoricalImportPreview(val fileName: String, val parsed: ParsedHistoricalImport, val summary: HistoricalImportSummary)`
    - `data class HistoricalImportResult(val importedCycles: Int, val importedNotes: Int)`
    - `sealed class HistoricalImportError`:
      - `object EmptyFile : HistoricalImportError()`
      - `object IoError : HistoricalImportError()`
      - `data class InvalidHeader(val lineNumber: Int) : HistoricalImportError()`
      - `data class InvalidDateFormat(val lineNumber: Int) : HistoricalImportError()`
      - `data class InvalidRecordType(val lineNumber: Int, val rawValue: String) : HistoricalImportError()`
      - `data class InvalidFlowIntensity(val lineNumber: Int, val rawValue: String) : HistoricalImportError()`
      - `data class MalformedFile(val lineNumber: Int) : HistoricalImportError()`
    - `sealed class HistoricalImportParseResult`:
      - `data class Success(val parsed: ParsedHistoricalImport) : HistoricalImportParseResult()`
      - `data class Failure(val error: HistoricalImportError) : HistoricalImportParseResult()`
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/repository/HistoricalDataParser.kt` (pure domain interface: `fun parse(rawContent: String, fileName: String? = null): HistoricalImportParseResult`).
  - [x] Update `app/src/main/java/com/example/myfoodtracker/data/dao/DailyEntryDao.kt` (no schema bump, `AppDatabase` stays v5):
    - Add `@Insert(onConflict = OnConflictStrategy.IGNORE) fun insertPeriodLogIgnore(log: PeriodLogEntity): Long`
    - Add `@Transaction fun applyHistoricalImport(entriesToUpsert: List<DailyEntryEntity>, periodLogsToWrite: List<PeriodLogEntity>, overwriteExistingPeriodLogs: Boolean)`:
      - Upserts every `DailyEntryEntity` in `entriesToUpsert`.
      - For each `PeriodLogEntity` in `periodLogsToWrite`: if `overwriteExistingPeriodLogs`, calls `updatePeriodLogByDate(log.date, log.flowIntensity, log.isConfirmed)` and if `0` rows updated calls `insertPeriodLog(log)`; otherwise calls `insertPeriodLogIgnore(log)` so existing period rows are kept untouched on date conflict.
  - [x] Update `app/src/main/java/com/example/myfoodtracker/domain/repository/DailyEntryRepository.kt` and `app/src/main/java/com/example/myfoodtracker/data/repository/DailyEntryRepositoryImpl.kt`:
    - Add `fun applyHistoricalImport(entriesToUpsert: List<DailyEntry>, periodLogsToWrite: List<PeriodLog>, overwriteExistingPeriodLogs: Boolean)` delegating to `dailyEntryDao.applyHistoricalImport(...)` via existing private `.toEntity()` mappers (`AD-3`).

- [x] Task 2: `HistoricalImportParser` & `HistoricalImportFileReader` in `data/export/` (AC: #1, #2, #3)
  - [x] Create `app/src/main/java/com/example/myfoodtracker/data/export/HistoricalImportParser.kt` implementing `HistoricalDataParser`:
    - Strip leading UTF-8 BOM (`\uFEFF`) before format detection.
    - Detect JSON when trimmed content starts with `[` or `{`, or when `fileName` ends with `.json` (case-insensitive); otherwise parse as RFC 4180 CSV.
    - Return `Failure(HistoricalImportError.EmptyFile)` when content is blank or yields 0 valid records.
    - **CSV parser (RFC 4180)**:
      - Character-level state machine handling quoted fields, `""` escapes, commas/newlines inside quotes, `\r\n`/`\n`/`\r`, and exact 1-based starting line number per logical record.
      - Validate header contains required `date` and `record_type` columns (case-insensitive, trimmed); support optional `flow_intensity` (alias `intensity`), `symptoms`, `note`, `mood`, `energy_level` (alias `energy`), `sleep_quality` (alias `sleep`). Missing required columns в†’ `InvalidHeader(headerLineNumber)`.
      - Unterminated quote в†’ `MalformedFile(recordStartLineNumber)`.
      - Validate every non-blank row: strict ISO-8601 `YYYY-MM-DD` regex + `LocalDate.parse` (`InvalidDateFormat(line)`), `record_type` in `{period_start, period_ongoing, period_end, note}` (`InvalidRecordType(line, raw)`), optional `flow_intensity` in `{SPOTTING, LIGHT, MEDIUM, HEAVY}` (`InvalidFlowIntensity(line, raw)`).
      - Split `symptoms` on `;`, trim, drop blanks, lowercase (`Locale.ROOT`), deduplicate.
    - **JSON parser (`org.json.JSONArray` / `org.json.JSONObject`)**:
      - Pre-scan character offsets to record the exact 1-based line number of each top-level array element (ignoring strings/escapes at depth 1) so every element validation error reports the exact line number.
      - Reject non-array JSON or syntax errors with `MalformedFile(lineNumber)`.
      - Support both nested `period: { "active": true, "flow": "MEDIUM" }` and flat `record_type` + `flow_intensity`/`intensity`, plus optional `mood`, `energy_level`/`energyLevel`, `sleep_quality`/`sleepQuality`, `symptoms` (JSON array of strings or semicolon-delimited string), `note`.
      - Validate `date` strictly (`InvalidDateFormat(line)`), `record_type` if present (`InvalidRecordType(line, raw)`), and `flow`/`flow_intensity` if present (`InvalidFlowIntensity(line, raw)`).
    - **Period range expansion & same-date consolidation (`AD-12`)**:
      - Sort period markers by date; expand each paired `period_start` в†’ `period_end` (when no newer `period_start` intervenes and `0 <= ChronoUnit.DAYS.between(start, end) <= 30`) into daily `PeriodLog` rows, filling intermediate dates that lack explicit rows with `FlowIntensity.MEDIUM` while preserving explicit flow on start/ongoing/end days.
      - Consolidate multiple rows for the same `LocalDate` within the same file (append differing non-empty notes with `\n`, union symptoms case-insensitively, keep first non-null mood/energy/sleep, keep explicit period flow).
      - Only create a `DailyEntry` for a date when at least one of `mood`, `energyLevel`, `sleepQuality`, `symptoms`, or `freeformNote` is non-empty (never create blank `DailyEntry` rows for period-only rows). If parsing yields zero `PeriodLog` and zero `DailyEntry` records (e.g., JSON objects with `"period": { "active": false }` and no notes/chips), return `Failure(HistoricalImportError.EmptyFile)`.
  - [x] Create `app/src/main/java/com/example/myfoodtracker/data/export/HistoricalImportFileReader.kt`:
    - Holds `private val context: Context` (matching `LogExportFileWriter` pattern вЂ” `SettingsViewModel` never touches `Context` or `Uri`).
    - `fun readUtf8(uri: Uri): String`: opens `context.contentResolver.openInputStream(uri)`, enforces a safety size guard (e.g., `MAX_IMPORT_BYTES = 10 * 1024 * 1024` / 10 MB to prevent OOM on accidentally picked binary files), reads UTF-8 text, and closes the stream.

- [x] Task 3: Domain UseCases for Preview & Atomic Commit (AC: #2, #3, #4, #5, #6)
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/usecase/PreviewHistoricalImportUseCase.kt` (`AD-4`, `operator fun invoke`):
    - Injects `historicalDataParser: HistoricalDataParser`, `dailyEntryRepository: DailyEntryRepository`, `periodRepository: PeriodRepository`, `predictCyclesUseCase: PredictCyclesUseCase`.
    - Parses `rawContent` via `historicalDataParser.parse(rawContent, fileName)`.
    - On `Failure`, returns `Failure(error)` immediately (zero DB queries/writes).
    - On `Success(parsed)`:
      - Computes `cycleCount = predictCyclesUseCase.reconstructPeriodSpans(parsed.periodLogs).size` (`AD-11` single source of truth).
      - Computes `noteCount = parsed.dailyEntries.size`, `startYear`, `endYear` across all imported dates.
      - Queries existing `dailyEntryRepository.getEntriesByDateRange(minDate, maxDate)` and `periodRepository.getLogsByDateRange(minDate, maxDate)` to count `conflictingDateCount` (number of unique imported dates that overlap an existing `DailyEntry` or `PeriodLog` on that date).
      - Returns `HistoricalImportPreview(fileName, parsed, summary)`.
  - [x] Create `app/src/main/java/com/example/myfoodtracker/domain/usecase/CommitHistoricalImportUseCase.kt` (`AD-4`, `operator fun invoke`):
    - Injects `dailyEntryRepository: DailyEntryRepository`, `periodRepository: PeriodRepository`, `predictCyclesUseCase: PredictCyclesUseCase`.
    - `operator fun invoke(parsed: ParsedHistoricalImport, strategy: ImportConflictStrategy, nowMillis: Long = System.currentTimeMillis()): HistoricalImportResult`:
      - If `parsed.dailyEntries.isEmpty() && parsed.periodLogs.isEmpty()`, returns `HistoricalImportResult(0, 0)` with zero writes.
      - Resolves `entriesToUpsert`:
        - For `OVERWRITE_EXISTING`: use `parsed.dailyEntries.map { it.copy(updatedAt = nowMillis) }`.
        - For `MERGE_NON_EMPTY`: load existing entries in `[minDate, maxDate]` keyed by `date`, and for each imported entry:
          - If no existing entry: upsert imported entry (`updatedAt = nowMillis`).
          - If existing entry exists: merge per `AD-12` вЂ” `mood = existing.mood ?: imported.mood`, `energyLevel = existing.energyLevel ?: imported.energyLevel`, `sleepQuality = existing.sleepQuality ?: imported.sleepQuality`, `symptoms = (existing.symptoms + imported.symptoms).distinctBy { it.lowercase(Locale.ROOT) }`, `freeformNote = mergeNotes(existing.freeformNote, imported.freeformNote)`, `updatedAt = nowMillis`.
      - Calls `dailyEntryRepository.applyHistoricalImport(entriesToUpsert, parsed.periodLogs, overwriteExistingPeriodLogs = strategy == ImportConflictStrategy.OVERWRITE_EXISTING)` (single atomic Room `@Transaction`).
      - Returns `HistoricalImportResult(importedCycles = predictCyclesUseCase.reconstructPeriodSpans(parsed.periodLogs).size, importedNotes = parsed.dailyEntries.size)`.

- [x] Task 4: `SettingsViewModel` State Machine, Koin DI & UI (`SettingsFragment` + Dialog) (AC: #1, #3, #4, #5, #6, #7)
  - [x] Create `app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/model/HistoricalImportState.kt` (pure JVM, zero Android imports):
    - `sealed class HistoricalImportState`:
      - `object Idle : HistoricalImportState()`
      - `object Parsing : HistoricalImportState()`
      - `data class ConfirmRequired(val preview: HistoricalImportPreview, val selectedStrategy: ImportConflictStrategy = ImportConflictStrategy.MERGE_NON_EMPTY) : HistoricalImportState()`
      - `object Committing : HistoricalImportState()`
      - `data class Completed(val result: HistoricalImportResult) : HistoricalImportState()`
      - `data class Error(val error: HistoricalImportError) : HistoricalImportState()`
  - [x] Update `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/SettingsViewModel.kt`:
    - Add `previewHistoricalImportUseCase: PreviewHistoricalImportUseCase`, `commitHistoricalImportUseCase: CommitHistoricalImportUseCase`, and `ioDispatcher: CoroutineDispatcher = Dispatchers.IO` (keep `backgroundDispatcher: CoroutineDispatcher = Dispatchers.Default` intact).
    - Expose `val importState: LiveData<HistoricalImportState>`.
    - Implement:
      - `fun onImportReadingStarted()` в†’ sets `HistoricalImportState.Parsing`.
      - `fun onImportReadFailed()` в†’ sets `HistoricalImportState.Error(HistoricalImportError.IoError)`.
      - `fun parseHistoricalImport(fileName: String, rawContent: String)` в†’ runs `previewHistoricalImportUseCase(fileName, rawContent)` on `ioDispatcher` inside `viewModelScope.launch`; emits `ConfirmRequired(preview)` or `Error(error)`.
      - `fun selectImportConflictStrategy(strategy: ImportConflictStrategy)` в†’ updates `selectedStrategy` when in `ConfirmRequired` (preserved across rotation).
      - `fun confirmHistoricalImport()` в†’ guards on `ConfirmRequired`, sets `Committing`, runs `commitHistoricalImportUseCase(preview.parsed, selectedStrategy)` on `ioDispatcher`, then on Main calls `refreshCycleSettings()` and sets `Completed(result)` (or `Error(IoError)` on unexpected exception).
      - `fun cancelHistoricalImport()` / `fun clearImportState()` в†’ sets `Idle`.
  - [x] Update `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt`:
    - Register `single<HistoricalDataParser> { HistoricalImportParser() }`, `single { HistoricalImportFileReader(androidContext()) }`, `factory { PreviewHistoricalImportUseCase(get(), get(), get(), get()) }`, `factory { CommitHistoricalImportUseCase(get(), get(), get()) }`.
    - Update `viewModel { SettingsViewModel(...) }` to pass `PreviewHistoricalImportUseCase` and `CommitHistoricalImportUseCase`.
  - [x] Update `app/src/main/res/values/strings.xml` with calm, non-judgmental strings (`EXPERIENCE.md` Voice & Tone):
    - Section/card: `settings_section_import` (`"Historical Data Import"`), `settings_import_description` (`"Import past period dates and journal notes from a local CSV or JSON file."`), `settings_import_button` (`"Import Historical Data"`), `a11y_import_button`.
    - Dialog: `import_dialog_title` (`"Import Historical Data"`), `import_dialog_summary_format` (`"Found %1$d cycles and %2$d notes (%3$s). Import to device?"`), `import_dialog_year_range_format` (`"%1$dвЂ“%2$d"`), `import_dialog_conflict_notice` (`"%1$d dates already have local entries. Choose how to handle conflicts:"`), `import_strategy_merge` (`"Merge Non-Empty"`), `import_strategy_overwrite` (`"Overwrite Existing"`), `import_dialog_confirm` (`"Confirm Import"`).
    - Inline errors (`@color/danger`): `import_error_empty` (`"No valid records found in file."`), `import_error_io` (`"Could not read the selected file."`), `import_error_invalid_date` (`"Import stopped: invalid date format on line %1$d."`), `import_error_invalid_record_type` (`"Import stopped: invalid record type on line %1$d."`), `import_error_invalid_flow` (`"Import stopped: invalid flow intensity on line %1$d."`), `import_error_invalid_header` (`"Import stopped: missing required columns on line %1$d."`), `import_error_malformed` (`"Import stopped: malformed file on line %1$d."`).
    - Completion feedback: `import_success_format` (`"Imported %1$d cycles and %2$d notes."`).
  - [x] Create `app/src/main/res/layout/dialog_historical_import.xml`:
    - Centered M3 dialog body (`padding="@dimen/padding_card_large"` `24dp` matching `{spacing.5}`):
      - `tv_import_file_name` (`14sp` bold, `@color/ink_primary`)
      - `tv_import_summary` (`14sp`, `@color/ink_secondary`, `fontFeatureSettings="tnum"`)
      - Conflict container (`id="@+id/container_import_conflict"`, `visibility="gone"`):
        - `tv_import_conflict_notice` (`13sp`, `@color/ink_primary`, `fontFeatureSettings="tnum"`)
        - `MaterialButtonToggleGroup` (`id="@+id/toggle_import_strategy"`, `singleSelection="true"`, `selectionRequired="true"`) with `btn_import_merge` (`"Merge Non-Empty"`, `minHeight="@dimen/min_touch_target"`) and `btn_import_overwrite` (`"Overwrite Existing"`, `minHeight="@dimen/min_touch_target"`).
  - [x] Update `app/src/main/res/layout/fragment_settings.xml`:
    - Add the **Historical Data Import** `MaterialCardView` (`id="@+id/card_historical_import"`, `@color/surface_raised`, `@dimen/radius_card_medium`, `1dp` `@color/border_hairline` stroke, `1dp` elevation) placed right below `card_cycle_settings` and above Export Logs:
      - `tv_import_section_title` (`@string/settings_section_import`, `@color/ink_primary`, `16sp` bold)
      - `tv_import_description` (`@string/settings_import_description`, `@color/ink_secondary`, `13sp`)
      - `tv_import_error` (`@color/danger`, `13sp`, `visibility="gone"`) вЂ” inline validation/empty/I/O error display
      - `btn_import_historical_data` (`MaterialButton`, `OutlinedButton`, `minHeight="@dimen/min_touch_target"`, `@string/settings_import_button`, `textColor="@color/period_confirmed"`, `strokeColor="@color/period_confirmed"`).
    - Preserve all existing view IDs and sections untouched.
  - [x] Update `app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/SettingsFragment.kt`:
    - Inject `private val importFileReader: HistoricalImportFileReader by inject()`.
    - Register `openImportDocumentLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> ... }`:
      - If `uri == null`, return silently.
      - Otherwise resolve `displayName = resolveDisplayName(uri) ?: DEFAULT_IMPORT_NAME`, call `viewModel.onImportReadingStarted()`, read UTF-8 content on `Dispatchers.IO` inside `viewLifecycleOwner.lifecycleScope.launch` (catching `CancellationException` to call `viewModel.cancelHistoricalImport()` if view destruction cancels the read before handoff, so `importState` never gets stuck in `Parsing`), and pass `(displayName, rawContent)` to `viewModel.parseHistoricalImport(...)` (or `viewModel.onImportReadFailed()` on I/O exception).
    - Wire `binding.btnImportHistoricalData.setOnClickListener { launchImportPicker() }` with `warmResumeLockGate.markExternalPickerLaunched()` / `clearExternalPickerExemption()`.
    - Observe `viewModel.importState` with `viewLifecycleOwner`:
      - `Idle`: enable `btnImportHistoricalData`; dismiss `importDialog`.
      - `Parsing` / `Committing`: hide `tvImportError`, disable `btnImportHistoricalData` (and dialog buttons while committing).
      - `ConfirmRequired`: hide `tvImportError`, show/update **Historical Import Summary Dialog** (using `DialogHistoricalImportBinding`, positive button tinted `@color/period_confirmed`, negative `[Cancel]` calling `viewModel.cancelHistoricalImport()`, initializing `toggleImportStrategy` from `state.selectedStrategy` before attaching its checked listener so rotation restores the user's choice without feedback loops, and positive `[Confirm Import]` calling `viewModel.confirmHistoricalImport()`).
      - `Completed`: dismiss `importDialog`, re-enable button, show calm confirmation Snackbar + TalkBack announcement (`import_success_format`), call `viewModel.clearImportState()`.
      - `Error`: dismiss `importDialog`, re-enable button, render mapped error text in `binding.tvImportError` (`View.VISIBLE`, `@color/danger`) and call `binding.root.announceForAccessibility(errorText)`.
    - Dismiss `importDialog` and nullify `importDialogBinding` in `onDestroyView()` (`AD-5`).

- [x] Task 5: Unit Tests & Automated Verification (AC: #1..#7)
  - [x] Create `app/src/test/java/com/example/myfoodtracker/data/export/HistoricalImportParserTest.kt`:
    - Valid RFC 4180 CSV with `period_start`, `period_ongoing`, `period_end`, `note`, semicolon symptoms, quoted commas, escaped `""`, and multi-line quoted notes.
    - UTF-8 BOM stripping (`\uFEFF`) and CRLF (`\r\n`) handling.
    - Paired `period_start` в†’ `period_end` expansion without `period_ongoing` rows (fills intermediate days with `MEDIUM`, preserves explicit flows, does not bridge across an intervening `period_start`).
    - Valid JSON array in both nested `period` object format (`addendum.md` В§3.2) and flat `record_type` format.
    - Exact 1-based line-number errors: malformed ISO date (including after a multi-line quoted CSV note and inside JSON arrays), invalid `record_type`, invalid `flow_intensity`, missing CSV header columns, malformed JSON syntax, empty/0-row CSV and `[]` JSON (`EmptyFile`).
    - Same-date consolidation within a single file and no empty `DailyEntry` created for period-only rows.
  - [x] Create `app/src/test/java/com/example/myfoodtracker/domain/usecase/HistoricalImportUseCasesTest.kt`:
    - `PreviewHistoricalImportUseCase`: accurate cycle count (using `PredictCyclesUseCase` contiguity), note count, single-year vs. multi-year range, and conflicting date count across both `DailyEntryRepository` and `PeriodRepository`; zero DB writes on validation failure.
    - `CommitHistoricalImportUseCase`:
      - `MERGE_NON_EMPTY`: appends differing non-empty notes with `\n`, avoids duplicating identical notes, unions symptoms case-insensitively, keeps existing non-null `mood`/`energyLevel`/`sleepQuality`, fills null fields from import, and passes `overwriteExistingPeriodLogs = false` so existing `period_logs` stay untouched.
      - `OVERWRITE_EXISTING`: replaces conflicting `daily_entries` and passes `overwriteExistingPeriodLogs = true` while leaving non-imported dates untouched.
      - Single atomic `applyHistoricalImport` call per commit.
  - [x] Update `app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/SettingsViewModelTest.kt`:
    - Pass new UseCases + `ioDispatcher = testDispatcher` into `SettingsViewModel` (keeping all 51 existing tests green).
    - Add tests for `parseHistoricalImport` (success в†’ `ConfirmRequired`, error в†’ `Error`), `selectImportConflictStrategy`, `confirmHistoricalImport` (commits on `ioDispatcher`, refreshes `cycleSettingsState` immediately so adaptive average/anomalies reflect imported cycles, emits `Completed`), `cancelHistoricalImport`, and `onImportReadFailed`.
  - [x] Run `.\gradlew.bat testDebugUnitTest compileDebugSources :app:assembleDebug :app:assembleDebugAndroidTest` and verify all tests pass with zero errors.
  - [x] Document explicit manual on-device testing checklist in Completion Notes (no Android emulator execution per workspace policy).

### Review Findings

- [x] [Review][Patch] (High) Guard JSON `null` values in `parseJsonElement` (`isNull(...)` checks for string fields, `period`, and `symptoms` array elements) so AOSP `org.json` does not return literal `"null"` or reject `"period": null` [app/src/main/java/com/example/myfoodtracker/data/export/HistoricalImportParser.kt:241-319]
- [x] [Review][Patch] (High) Fix O(NВІ) `topLevelElementLines` pre-scan, primitive-element line-number desync, and missing `\r`-only line counting in both JSON and quoted CSV fields [app/src/main/java/com/example/myfoodtracker/data/export/HistoricalImportParser.kt:98-102,325-371]
- [x] [Review][Patch] (High) Fix coroutine cancellation and import state-machine races: rethrow `CancellationException` & catch unexpected errors in `parseHistoricalImport`/`confirmHistoricalImport`, cancel/guard in-flight `parseJob`, ignore `cancelHistoricalImport()` while `Committing`, and disable dialog cancelability + `toggleImportStrategy` during `Committing` [app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/SettingsViewModel.kt:267-319; app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/SettingsFragment.kt:675-679,770-776,807-810]
- [x] [Review][Patch] (Medium) Eliminate mutable `lastJsonElementError` instance field on singleton `HistoricalImportParser` by returning a local sealed result from `parseJsonElement` [app/src/main/java/com/example/myfoodtracker/data/export/HistoricalImportParser.kt:239]
- [x] [Review][Patch] (Medium) Apply `{rounded.lg}` (`16dp`) corner radius and `@color/surface_raised` theme overlay to the Historical Import Summary Dialog per AC #4 [app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/SettingsFragment.kt:770; app/src/main/res/values/themes.xml]
- [x] [Review][Patch] (Medium) Tighten RFC 4180 CSV parser: reject mid-field unquoted `"`, reject non-delimiter trailing characters after a closing `"`, and reject duplicate mapped header columns [app/src/main/java/com/example/myfoodtracker/data/export/HistoricalImportParser.kt:105-110,141-144]
- [x] [Review][Patch] (Medium) Fix same-date blank vs. explicit period flow precedence (do not let blank flow lock in `MEDIUM` over a same-date explicit flow) and break same-date ties (`PERIOD_START` before `PERIOD_ONGOING` before `PERIOD_END`) in `buildParsed` [app/src/main/java/com/example/myfoodtracker/data/export/HistoricalImportParser.kt:396-433]
- [x] [Review][Patch] (Medium) Use strict UTF-8 decoding (`CodingErrorAction.REPORT`) in `HistoricalImportFileReader.readUtf8` and move `resolveDisplayName(uri)` onto `Dispatchers.IO` [app/src/main/java/com/example/myfoodtracker/data/export/HistoricalImportFileReader.kt:40; app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/SettingsFragment.kt:647]
- [x] [Review][Patch] (Medium) Strengthen test coverage: verify `confirmHistoricalImport()` refreshes `cycleSettingsState` with imported cycles in `SettingsViewModelTest`, add `DailyEntryRepositoryImpl.applyHistoricalImport` tests, and cover JSON `null` handling, `\r`-only line numbers, and ViewModel error/cancellation paths [app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/SettingsViewModelTest.kt:1010-1029; app/src/test/java/com/example/myfoodtracker/data/repository/DailyEntryRepositoryImplTest.kt]
- [x] [Review][Patch] (Low) Compute `conflictingDateCount` per table (`(entryDates в€© existingEntryDates) в€Є (periodDates в€© existingPeriodDates)`) and guard `allDates.isEmpty()` before `min()`/`max()` in `PreviewHistoricalImportUseCase` [app/src/main/java/com/example/myfoodtracker/domain/usecase/PreviewHistoricalImportUseCase.kt:42-56]
- [x] [Review][Patch] (Low) Clean up `CommitHistoricalImportUseCase`: remove unused `periodRepository` constructor dependency, treat blank existing chip fields as empty in `MERGE_NON_EMPTY`, return `null` instead of `""` in `mergeNotes(null, "")`, and avoid duplicating an already-appended note segment on re-import [app/src/main/java/com/example/myfoodtracker/domain/usecase/CommitHistoricalImportUseCase.kt:19,52-57,81-86; app/src/main/java/com/example/myfoodtracker/di/AppModule.kt:105]
- [x] [Review][Patch] (Low) Polish Historical Import dialog & feedback: format single-year imports as `"2024"` instead of `"2024вЂ“2024"`, refresh `tvImportFileName`/`tvImportSummary` in `updateImportDialog`, use `<plurals>` for cycle/note/date counts, and avoid double TalkBack announcement with Snackbar [app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/SettingsFragment.kt:692-693,738-748,788-805; app/src/main/res/values/strings.xml]

## Dev Notes

### Why This Story Exists (Root Cause & Goals)
- Users migrating to MyNotes from legacy period/journal trackers have multi-year history that is impractical to re-enter day by day (UJ-5 / FR-11).
- Story 4.1 & 4.2 built the `PredictCyclesUseCase` rolling-average engine and Settings Cycle & Rhythm UI; Story 5.1 enables users to populate years of history in one atomic operation so Calendar pill bars, status dots, and rolling-average predictions initialize immediately without risking partial/corrupted writes or silently overwriting existing notes.

### Architecture Compliance & Guardrails
- **AD-1 (Clean Architecture Layer Boundaries):**
  - `domain/model/HistoricalImportModels.kt`, `domain/repository/HistoricalDataParser.kt`, `PreviewHistoricalImportUseCase.kt`, and `CommitHistoricalImportUseCase.kt` MUST have **zero** Android, Room, or `org.json` imports.
  - `data/export/HistoricalImportParser.kt` implements `HistoricalDataParser` and may use `org.json.JSONArray` / `org.json.JSONObject` (built into Android runtime AND already present in `app/build.gradle.kts` line 69 as `testImplementation("org.json:json:20240303")`).
  - `SettingsViewModel` holds NO `Context`, NO `Uri`, and NO resolved strings вЂ” `SettingsFragment` reads bytes via `HistoricalImportFileReader` (on `Dispatchers.IO`) and maps `HistoricalImportError` to localized `strings.xml` resources.
- **AD-2 & AD-12 (Off-Main-Thread Parsing & Atomic Room `@Transaction`):**
  - File reading, CSV/JSON parsing, conflict detection, and the Room `@Transaction` commit MUST run off the main thread (`Dispatchers.IO`).
  - All `daily_entries` and `period_logs` writes execute inside a single `@Transaction` method (`DailyEntryDao.applyHistoricalImport`) so any error rolls back completely with zero partial writes.
- **AD-4 (UseCase Factory Pattern):**
  - `PreviewHistoricalImportUseCase` and `CommitHistoricalImportUseCase` expose `operator fun invoke(...)` and are registered as `factory` in `AppModule.kt`.
- **AD-5 (Fragment View Binding Lifecycle Safety):**
  - Observe `viewModel.importState` with `viewLifecycleOwner`; dismiss `importDialog` and nullify `importDialogBinding` in `onDestroyView()`.
- **AD-9 (No Database Schema Bump):**
  - `AppDatabase` stays at version 5. Do **NOT** modify `AppDatabase.kt`, entity schemas, `BackupDatabaseUseCase.kt`, or `DatabaseBackupManager.kt` (v5 backup/restore lockstep is Story 5.2).
- **AD-10 (Nutrition Isolation):**
  - Do **NOT** touch Nutrition DAOs, entities, UseCases, ViewModels, or UI. Use warm MyNotes tokens (`@color/surface_raised`, `@color/border_hairline`, `@color/ink_primary`, `@color/ink_secondary`, `@color/period_confirmed`, `@color/danger`) for the Historical Data Import card and dialog.
- **AD-11 (Single Source of Truth for Period Spans):**
  - Reuse `PredictCyclesUseCase.reconstructPeriodSpans(logs)` (already `internal` in `domain/usecase/PredictCyclesUseCase.kt`) to compute the preview/result cycle count so the preview count matches the Calendar and Prediction Engine 1:1.
- **AD-13 / Warm-Resume Passcode Exemption:**
  - Always call `warmResumeLockGate.markExternalPickerLaunched()` right before `openImportDocumentLauncher.launch(IMPORT_MIME_TYPES)` and `warmResumeLockGate.clearExternalPickerExemption()` in `catch`.

### Existing Files to Touch (Current State -> Changes -> Preserved Behaviors)

1. `app/src/main/java/com/example/myfoodtracker/data/dao/DailyEntryDao.kt` (**UPDATE**):
   - **Current state:** Contains `upsert`, `getByDate`, `getByDateRange`, `deleteByDate`, `hasAnyEntries`, `insertPeriodLog`, `updatePeriodLogByDate`, `deletePeriodLogByDate`, and `@Transaction fun saveDailyRecord(...)`.
   - **What changes:** Add `@Insert(onConflict = OnConflictStrategy.IGNORE) fun insertPeriodLogIgnore(log: PeriodLogEntity): Long` and `@Transaction fun applyHistoricalImport(entriesToUpsert: List<DailyEntryEntity>, periodLogsToWrite: List<PeriodLogEntity>, overwriteExistingPeriodLogs: Boolean)`.
   - **Preserve:** `saveDailyRecord` and all existing queries untouched.
2. `app/src/main/java/com/example/myfoodtracker/domain/repository/DailyEntryRepository.kt` & `app/src/main/java/com/example/myfoodtracker/data/repository/DailyEntryRepositoryImpl.kt` (**UPDATE**):
   - **Current state:** Exposes single-date/range CRUD and `saveDailyRecord`.
   - **What changes:** Add `applyHistoricalImport(entriesToUpsert: List<DailyEntry>, periodLogsToWrite: List<PeriodLog>, overwriteExistingPeriodLogs: Boolean)` delegating to `dailyEntryDao.applyHistoricalImport(...)`.
   - **Preserve:** All existing methods and private `.toEntity()` / `.toDomainOrNull()` mappers.
3. `app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/SettingsViewModel.kt` (**UPDATE**):
   - **Current state:** 9 required constructor params + defaulted `backgroundDispatcher`. Manages profile, passcode lock, cycle baseline/anomalies, export, backup, restore, and logout.
   - **What changes:** Add `previewHistoricalImportUseCase`, `commitHistoricalImportUseCase`, and defaulted `ioDispatcher: CoroutineDispatcher = Dispatchers.IO`; expose `importState: LiveData<HistoricalImportState>`; add `onImportReadingStarted()`, `onImportReadFailed()`, `parseHistoricalImport(...)`, `selectImportConflictStrategy(...)`, `confirmHistoricalImport()`, `cancelHistoricalImport()`, `clearImportState()`; call `refreshCycleSettings()` after successful import commit.
   - **Preserve:** All existing LiveData streams, passcode lock coroutines, cycle settings validation, export/backup/restore state machines, and logout logic.
4. `app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/SettingsFragment.kt` (**UPDATE**):
   - **Current state:** Handles profile, Passcode Lock switch + PIN dialogs, Cycle & Rhythm card + anomaly rows, Export Logs, and Backup & Restore with SAF launchers and `warmResumeLockGate`.
   - **What changes:** Inject `HistoricalImportFileReader`; register `openImportDocumentLauncher`; wire `btnImportHistoricalData` with `warmResumeLockGate` exemption; read picked file on `Dispatchers.IO` via `viewLifecycleOwner.lifecycleScope`; observe `viewModel.importState` to render inline `@color/danger` errors in `tvImportError`, show/update the Historical Import Summary Dialog (`DialogHistoricalImportBinding`) with optional `[Merge Non-Empty]` / `[Overwrite Existing]` conflict toggle, and show calm completion Snackbar; dismiss `importDialog` in `onDestroyView()`.
   - **Preserve:** All existing SAF launchers, dialogs, `suppressBaselineTextWatchers`, `anomalyRowBindings` in-place updates, and `onDestroyView()` cleanup.
5. `app/src/main/res/layout/fragment_settings.xml` & `app/src/main/res/values/strings.xml` (**UPDATE**):
   - **Current state:** Responsive `640dp`-max Settings column containing Profile, Passcode Lock, Cycle & Rhythm (`card_cycle_settings`), Export Logs, Backup & Restore, and Attribution.
   - **What changes:** Insert `card_historical_import` (`@color/surface_raised`, `1dp` `@color/border_hairline` stroke, `@dimen/radius_card_medium`) below `card_cycle_settings` with `tv_import_section_title`, `tv_import_description`, `tv_import_error` (`@color/danger`, `visibility="gone"`), and `btn_import_historical_data`; add import strings to `strings.xml`.
   - **Preserve:** Every existing card, view ID, and responsive `640dp` constraint.
6. `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt` (**UPDATE**):
   - **Current state:** Registers repositories, UseCases, `LogExportFileWriter`, `DatabaseBackupManager`, and `SettingsViewModel` (line 193).
   - **What changes:** Register `HistoricalDataParser` в†’ `HistoricalImportParser`, `HistoricalImportFileReader`, `PreviewHistoricalImportUseCase`, `CommitHistoricalImportUseCase`, and pass the two new UseCases to `SettingsViewModel`.
   - **Preserve:** All other Koin bindings.
7. **Calendar Tab Freshness (Already Handled вЂ” Verify Only):**
   - `CalendarFragment.onViewCreated()` already calls `calendarViewModel.refreshMonthData()` before `setupPager()` (Story 4.2), so switching from `Settings & Data` в†’ `Calendar / Notes` after an import automatically clears `monthCache` and renders all imported period bars, status dots, and rolling-average projections without modifying `CalendarFragment.kt`.

### New Files to Create

1. `app/src/main/java/com/example/myfoodtracker/domain/model/HistoricalImportModels.kt`
2. `app/src/main/java/com/example/myfoodtracker/domain/repository/HistoricalDataParser.kt`
3. `app/src/main/java/com/example/myfoodtracker/data/export/HistoricalImportParser.kt`
4. `app/src/main/java/com/example/myfoodtracker/data/export/HistoricalImportFileReader.kt`
5. `app/src/main/java/com/example/myfoodtracker/domain/usecase/PreviewHistoricalImportUseCase.kt`
6. `app/src/main/java/com/example/myfoodtracker/domain/usecase/CommitHistoricalImportUseCase.kt`
7. `app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/model/HistoricalImportState.kt`
8. `app/src/main/res/layout/dialog_historical_import.xml`
9. `app/src/test/java/com/example/myfoodtracker/data/export/HistoricalImportParserTest.kt`
10. `app/src/test/java/com/example/myfoodtracker/domain/usecase/HistoricalImportUseCasesTest.kt`

### Previous Story & Git Intelligence (Story 4.2 вЂ” commit `3377a36`)
- `SettingsFragment` already has `resolveDisplayName(uri)` (line 543) to display a clean file name without leaking raw content URIs вЂ” reuse it directly for the import preview dialog.
- `SettingsFragment` uses `DialogPasscodePinBinding` + `MaterialAlertDialogBuilder` with `dismiss*Dialog()` in `onDestroyView()` and `if (!isAdded || dialog?.isShowing == true) return` to prevent stacked dialogs on LiveData re-dispatch or rotation вЂ” mirror this exact pattern for `importDialog`.
- Canonical `DailyEntry` field values are defined in `DailyEntryOptions` (`domain/model/DailyRecord.kt`): `mood` (`pleasant`, `neutral`, `unpleasant`), `sleepQuality` (`well_rested`, `poor`), `energyLevel` (`high`, `low`), `symptoms` (`cramps`, `headache`, `bloating`, `backache`, `tender_breasts`). Normalize imported symptom/mood/energy/sleep tokens by trimming and lowercasing (`Locale.ROOT`) so imported chips highlight cleanly in `DailyEntryBottomSheet`.
- `SettingsViewModelTest.kt` uses `StandardTestDispatcher()` + `InstantTaskExecutorRule` + `advanceUntilIdle()` with pure fakes (no Mockito/MockK required).

### Anti-Patterns to Avoid
- **DO NOT** run file I/O or CSV/JSON parsing on the main thread (violates `AD-2` & `AD-12` and risks ANR on multi-year files).
- **DO NOT** write partial rows before full-file validation completes вЂ” validate 100% of rows first and commit only inside a single `@Transaction`.
- **DO NOT** split CSV lines with naive `String.split("\n")` / `line.split(",")` вЂ” that breaks RFC 4180 quoted commas, escaped `""`, and multi-line journal notes, and corrupts 1-based line numbers.
- **DO NOT** blindly expand a `period_start` without a matching `period_end` across an intervening `period_start` or across months (cap expansion at a single contiguous pair, `<= 30` days).
- **DO NOT** use `PeriodLogDao.upsert` (`REPLACE`) during `MERGE_NON_EMPTY` вЂ” `REPLACE` would overwrite existing flow intensity on date conflict; use `IGNORE` (`insertPeriodLogIgnore`) for `MERGE_NON_EMPTY` and `updatePeriodLogByDate` + `insertPeriodLog` for `OVERWRITE_EXISTING`.
- **DO NOT** forget `warmResumeLockGate.markExternalPickerLaunched()` before launching `openImportDocumentLauncher` (otherwise Passcode Lock triggers when returning from the SAF picker).
- **DO NOT** bump `AppDatabase` version or touch `BackupDatabaseUseCase` (that belongs to Story 5.2).
- **DO NOT** launch or run the Android emulator (workspace no-emulator policy; verify via `testDebugUnitTest`, `compileDebugSources`, `:app:assembleDebug`, `:app:assembleDebugAndroidTest`, and include a manual on-device testing checklist).

### Project Structure Notes
- Aligns with `ARCHITECTURE-SPINE.md` Structural Seed:
  - `data/export/HistoricalImportParser.kt`, `data/export/HistoricalImportFileReader.kt`
  - `data/dao/DailyEntryDao.kt`, `data/repository/DailyEntryRepositoryImpl.kt`
  - `domain/model/HistoricalImportModels.kt`, `domain/repository/HistoricalDataParser.kt`
  - `domain/usecase/PreviewHistoricalImportUseCase.kt`, `domain/usecase/CommitHistoricalImportUseCase.kt`
  - `presentation/ui/settings/SettingsFragment.kt`, `presentation/ui/settings/model/HistoricalImportState.kt`
  - `presentation/viewmodel/SettingsViewModel.kt`, `di/AppModule.kt`
  - `res/layout/fragment_settings.xml`, `res/layout/dialog_historical_import.xml`, `res/values/strings.xml`

### References
- [Source: _bmad-output/initiative-mynotes/archive-v6/epics.md#Story 5.1]
- [Source: _bmad-output/initiative-mynotes/prd-MyFoodTracker-2026-10-31/prd-MyFoodTracker-2026-10-31.md#FR-11, UJ-5, SM-3]
- [Source: _bmad-output/initiative-mynotes/prd-MyFoodTracker-2026-10-31/addendum.md#3. Historical Data Import Specification]
- [Source: _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md#AD-1, AD-2, AD-3, AD-4, AD-5, AD-6, AD-9, AD-10, AD-11, AD-12, AD-13]
- [Source: _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md#Component 6 Historical Import Summary Dialog, Component 9 Settings & Data Controls]
- [Source: _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md#Flow 5, Component 6, State Patterns, Voice and Tone]
- [Source: _bmad-output/implementation-artifacts/4-2-cycle-baseline-and-anomaly-inclusion-controls-in-settings.md]
- [Source: _bmad-output/project-context.md#Critical Implementation Rules & Development Workflow Rules]

## Dev Agent Record

### Agent Model Used

Mistral Vibe (Mistral AI coding agent), session of 2026-12-06

### Debug Log References

- `gradlew.bat testDebugUnitTest` в†’ BUILD SUCCESSFUL, 635 tests, 0 failures
  (51 pre-existing SettingsViewModel tests kept green; +24 parser tests,
  +9 use-case tests, +7 new ViewModel tests)
- `gradlew.bat compileDebugSources :app:assembleDebug :app:assembleDebugAndroidTest`
  в†’ BUILD SUCCESSFUL; `app-debug.apk` and `app-debug-androidTest.apk` produced

### Completion Notes List

- Ultimate context engine analysis completed - comprehensive developer guide created
- Task 1: Added `insertPeriodLogIgnore` (IGNORE conflict strategy) and the
  `@Transaction applyHistoricalImport(...)` DAO method вЂ” MERGE uses IGNORE so
  existing `period_logs` rows are never replaced; OVERWRITE uses
  `updatePeriodLogByDate` + insert-if-absent. Repository/Impl delegate via the
  existing `.toEntity()` mappers. No schema bump (AppDatabase stays v5).
- Task 2: `HistoricalImportParser` is a character-level RFC 4180 state machine
  (quoted fields, `""` escapes, embedded commas/newlines, `\r\n`/`\n`/`\r`,
  exact 1-based record start lines) plus a JSON array parser that pre-scans
  top-level element offsets to report exact element line numbers. Supports the
  nested `period` object shape and the flat `record_type` shape, `intensity`
  /`energy`/`sleep` header aliases, BOM stripping, `;`-separated symptoms,
  same-date consolidation, `period_start в†’ period_end` gap expansion capped at
  30 days without bridging across an intervening start, MEDIUM default flow,
  and no empty `DailyEntry` for period-only rows. `HistoricalImportFileReader`
  reads SAF URIs as UTF-8 with a chunked 10 MB OOM guard.
- Task 3: `PreviewHistoricalImportUseCase` (parse в†’ summary with AD-11 span
  count + unique conflicting-date count; zero DB access on validation failure)
  and `CommitHistoricalImportUseCase` (merge notes with `\n` append-differing,
  case-insensitive symptom union, keep-existing chips; single atomic
  `applyHistoricalImport` call; `nowMillis` injectable for tests).
- Task 4: `HistoricalImportState` machine in the ViewModel (Idle в†’ Parsing в†’
  ConfirmRequired в†’ Committing в†’ Completed/Error) with `ioDispatcher` injected
  separately from `backgroundDispatcher`; Koin registrations added;
  `card_historical_import` inserted below Cycle & Rhythm with warm tokens;
  summary dialog (`dialog_historical_import.xml`) with `tnum` tabular counts,
  Merge/Overwrite `MaterialButtonToggleGroup` (default Merge), positive button
  tinted `@color/period_confirmed`; SAF picker launched with
  `markExternalPickerLaunched()` / `clearExternalPickerExemption()`; cancelled
  picker returns silently; mid-read cancellation resets the state machine;
  inline `@color/danger` errors with TalkBack announcements; dialog dismissed
  and binding nullified in `onDestroyView()`.
- Task 5: Tests cover RFC 4180 edge cases, BOM/CRLF, range expansion
  (fill/preserve/no-bridge/>30-day cap), JSON both shapes, exact line-number
  errors, empty files, consolidation, both conflict strategies, single
  transaction call, and all ViewModel transitions.
- Test fakes in 6 pre-existing test files were extended with the new
  `DailyEntryRepository` / `DailyEntryDao` members (compile-only stubs; no
  behavior change to those tests).
- Deviation note: preview `cycleCount` uses `reconstructPeriodSpans(...).size`
  (contiguous span count) exactly as the story's AD-11 formula specifies.
- **Manual on-device testing checklist (NOT executed вЂ” no emulator per
  workspace policy):**
  1. Settings & Data в†’ "Import Historical Data" opens the SAF picker; pressing
     Back/cancel returns silently with no error and no DB change.
  2. Import the addendum В§3.1 sample CSV: dialog shows counts; confirm; check
     Calendar pill bars, status dots, and Cycle & Rhythm adaptive status update
     immediately.
  3. Import a JSON file in the В§3.2 nested shape; verify period day + notes.
  4. Re-import the same file: dialog shows the conflict notice; verify
     Merge Non-Empty keeps existing notes and appends differing ones, and
     Overwrite Existing replaces them.
  5. Import a file with a bad date/record type/flow в†’ inline red error with
     the exact line number; verify TalkBack announces it.
  6. Rotate the screen with the dialog open в†’ dialog and chosen strategy are
     restored.
  7. With Passcode Lock enabled, verify returning from the picker does not
     trigger the lock (warm-resume exemption).
  8. Regression-walk the other Settings cards (Profile, Passcode, Cycle &
     Rhythm, Export, Backup & Restore).

### File List

New files:
- app/src/main/java/com/example/myfoodtracker/domain/model/HistoricalImportModels.kt
- app/src/main/java/com/example/myfoodtracker/domain/repository/HistoricalDataParser.kt
- app/src/main/java/com/example/myfoodtracker/data/export/HistoricalImportParser.kt
- app/src/main/java/com/example/myfoodtracker/data/export/HistoricalImportFileReader.kt
- app/src/main/java/com/example/myfoodtracker/domain/usecase/PreviewHistoricalImportUseCase.kt
- app/src/main/java/com/example/myfoodtracker/domain/usecase/CommitHistoricalImportUseCase.kt
- app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/model/HistoricalImportState.kt
- app/src/main/res/layout/dialog_historical_import.xml
- app/src/test/java/com/example/myfoodtracker/data/export/HistoricalImportParserTest.kt
- app/src/test/java/com/example/myfoodtracker/domain/usecase/HistoricalImportUseCasesTest.kt

Modified files:
- app/src/main/java/com/example/myfoodtracker/data/dao/DailyEntryDao.kt
- app/src/main/java/com/example/myfoodtracker/domain/repository/DailyEntryRepository.kt
- app/src/main/java/com/example/myfoodtracker/data/repository/DailyEntryRepositoryImpl.kt
- app/src/main/java/com/example/myfoodtracker/presentation/viewmodel/SettingsViewModel.kt
- app/src/main/java/com/example/myfoodtracker/presentation/ui/settings/SettingsFragment.kt
- app/src/main/java/com/example/myfoodtracker/di/AppModule.kt
- app/src/main/res/layout/fragment_settings.xml
- app/src/main/res/values/strings.xml
- app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/SettingsViewModelTest.kt
- app/src/test/java/com/example/myfoodtracker/domain/usecase/HasCalendarHistoryUseCaseTest.kt
- app/src/test/java/com/example/myfoodtracker/domain/usecase/SaveDailyRecordUseCaseTest.kt
- app/src/test/java/com/example/myfoodtracker/domain/usecase/GetCalendarMonthUseCaseTest.kt
- app/src/test/java/com/example/myfoodtracker/domain/usecase/GetDailyRecordUseCaseTest.kt
- app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/CalendarViewModelTest.kt
- app/src/test/java/com/example/myfoodtracker/presentation/viewmodel/DailyEntryViewModelTest.kt
- app/src/test/java/com/example/myfoodtracker/data/repository/DailyEntryRepositoryImplTest.kt
- _bmad-output/initiative-mynotes/archive-v6/sprint-status.yaml

### Change Log

- 2026-12-06: Story 5.1 implemented вЂ” historical CSV/JSON import with atomic
  validation, RFC 4180 + JSON parsing with exact line-number errors, preview
  summary dialog, Merge/Overwrite conflict resolution, single-transaction
  commit, and 40 new JVM unit tests. All 635 tests pass; debug APKs assemble.
