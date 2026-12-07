# Adversarial Divergence Review: Architecture Spine (MyNotes)

**Target Artifact:** [`ARCHITECTURE-SPINE.md`](file:///c:/Users/Xenae/Documents/source/repos/AndroidStudioProjects/MyFoodTracker/_bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md)  
**Reviewer:** Adversarial Divergence Reviewer (Architecture Spine Gate)  
**Date:** 2026-11-13  
**Verdict:** **REJECT — CRITICAL DIVERGENCE VULNERABILITIES IDENTIFIED**  

---

## 1. Executive Summary

While [`ARCHITECTURE-SPINE.md`](file:///c:/Users/Xenae/Documents/source/repos/AndroidStudioProjects/MyFoodTracker/_bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md) succeeds at establishing broad Clean Architecture layer boundaries (AD-1), DI rules (AD-6), and FTS5 catalog isolation (AD-8), it contains **severe specification vacuums and self-contradictory boundaries** one level down.

An adversary constructing pairing units from this spine can easily produce independently compliant implementations that build without compiler errors but **fail fundamentally at runtime**: clashing state-mutation paths, split-brain backups, corrupted prediction math, orphaned entity lifecycles, and cold-start UI lockouts.

This review presents **7 concrete adversarial divergence attacks** where two units obey every AD to the letter yet result in incompatible systems, followed by actionable AD amendments to close each hole.

---

## 2. Adversarial Divergence Attacks

### Attack 1: `DatabaseBackupManager` vs. `CyclePredictionConfig`
**Category:** Split-Brain State & Inconsistent Backup Boundary  
**Severity:** **CRITICAL**  
**Units in Conflict:**
- Unit A: `data/backup/DatabaseBackupManager.kt` (Unified SQLite Backup & Restore)
- Unit B: `data/local/CycleConfigPreferences.kt` / `domain/usecase/CalculateCyclePredictionUseCase.kt` (Cycle Baseline & Anomaly Overrides)

#### The Divergence Mechanism
- **AD-9** states: *"DatabaseBackupManager snapshots and restores the unified AppDatabase file atomically."*
- **AD-11** states: *"User-configurable baseline lengths and per-cycle anomaly-inclusion overrides MUST be stored in SharedPreferences (not Room) for v1."*
- **Deferred 1** confirms: *"Storing cycle baseline and anomaly-inclusion flags in Room (for automatic backup portability) is deferred until a future schema bump; SharedPreferences handles v1."*

#### Runtime Failure Scenario
1. Developer A builds `DatabaseBackupManager` following AD-9. It creates a snapshot of `meals_database` (SQLite binary).
2. Developer B builds `CycleConfigPreferences` following AD-11, storing custom baseline cycle/duration values (e.g., 34 days cycle, 6 days bleeding) and per-cycle anomaly flags (`"anomaly_override_2025-04-12" = true`) into Android `SharedPreferences`.
3. The user exports a backup at $T_1$, configures 4 custom anomaly overrides, and later restores the $T_1$ backup on a new device (or after an app reinstall).
4. `DatabaseBackupManager` restores `meals_database` to $T_1$. However, `SharedPreferences` was never part of the backup!
5. **Result:** On a new device, all user baseline settings and anomaly inclusions are wiped, causing cycle prediction to silently revert to default 28/5. On the same device, `SharedPreferences` retains anomaly keys referencing cycle dates that no longer exist in the restored database, creating zombie configuration entries. This directly violates **FR-12** (*"Restoring an archive replaces local records cleanly without orphaned relationships"*).

#### Required Architectural Fix
- **Amend AD-9 & AD-11:** `DatabaseBackupManager` must not snapshot a bare `.db` file in isolation. Either `DatabaseBackupManager` must snapshot a composite `.zip` bundle containing `meals_database` + serialized `cycle_prefs.json` / `settings_prefs.json`, OR cycle configuration / anomaly flags must be stored in a dedicated Room table (`cycle_configuration` entity) inside `AppDatabase` v5 instead of being deferred to `SharedPreferences`.

---

### Attack 2: `CalendarViewModel` vs. `DailyEntryViewModel`
**Category:** State Mutation Visibility & Synchronous Query Deadlock  
**Severity:** **HIGH**  
**Units in Conflict:**
- Unit A: `presentation/viewmodel/CalendarViewModel.kt` + `presentation/ui/calendar/CalendarFragment.kt`
- Unit B: `presentation/viewmodel/DailyEntryViewModel.kt` + `presentation/ui/calendar/DailyEntryBottomSheet.kt`

#### The Divergence Mechanism
- **AD-2** mandates: *"Database queries and ViewModel updates operate synchronously on the main thread using .allowMainThreadQueries() in the Room DB builder. Coroutines/suspend functions are prohibited for local Room DAO access unless refactoring the underlying builder."*
- **AD-5** mandates: *"LiveData MUST always be observed using viewLifecycleOwner."*
- **AD-6** mandates: *"Centralized Koin DI Registration... viewModel for ViewModels (injected via by viewModel())."*
- **Consistency Conventions** specify: *"ViewModel exposes LiveData<ViewState>."*

#### Runtime Failure Scenario
1. Developer A builds `CalendarViewModel`. Adhering strictly to AD-2, `CalendarViewModel` loads entries synchronously: `dailyEntryDao.getEntriesForMonth(yearMonth)` returning a static `List<DailyEntryEntity>` wrapped into a `MutableLiveData<CalendarViewState>`.
2. Developer B builds `DailyEntryViewModel`. When the user taps a calendar cell, `DailyEntryBottomSheet` appears, user toggles "Period Active: ON", selects 2 symptoms, and taps "Save" (or dismisses). Adhering to AD-2, `DailyEntryViewModel` calls `dailyEntryDao.insert(entry)` and `periodLogDao.insert(log)` synchronously on the main thread and dismisses.
3. **Result:** `CalendarViewModel` is **completely unaware** that the database changed! Because Room DAOs return static `List` under AD-2, there is no active table observer. When `DailyEntryBottomSheet` closes, `CalendarFragment` shows the exact same stale calendar grid with missing status dots and missing period pill bars until the user swipes to another month and back.
4. If Developer A instead implements Room DAOs returning `LiveData<List<DailyEntryEntity>>` to get reactive invalidation, Room executes queries on Room's background executor, directly violating AD-2's prohibition on non-synchronous queries and main-thread assumptions.

#### Required Architectural Fix
- **Amend AD-2 & Consistency Conventions:** Clarify DAO return types. DAOs that drive presentation UI MUST return reactive `LiveData<List<T>>` (which Room dispatches via `InvalidationTracker`), while repository write operations (`insert`, `update`, `delete`) execute synchronously via `allowMainThreadQueries()`. Alternatively, define an explicit in-memory UI event bus or mandate shared Activity-scoped ViewModel communication (`by activityViewModel()`) for Calendar and Daily Sheet.

---

### Attack 3: `HistoricalImportUseCase` vs. `CalculateCyclePredictionUseCase`
**Category:** Sparse Date Import vs. In-Memory Contiguity Desynchronization  
**Severity:** **HIGH**  
**Units in Conflict:**
- Unit A: `data/export/HistoricalImportParser.kt` + `domain/usecase/ImportHistoricalDataUseCase.kt`
- Unit B: `domain/usecase/CalculateCyclePredictionUseCase.kt` + `domain/model/PeriodSpan.kt`

#### The Divergence Mechanism
- **AD-11** specifies: *"Contiguous PeriodSpan reconstruction (gap <= 1 day), anomaly filtering (< 18 or > 60 days), and rolling-average projection (28/5 cold-start, 3–6 cycle rolling average) MUST live in a single domain/usecase/ UseCase..."*
- **AD-12** specifies: *"Historical CSV/JSON import MUST validate all rows before writing and commit in a single atomic Room @Transaction using date-level merge (YYYY-MM-DD): for daily_entries, append differing non-empty freeformNote... for period_logs, keep the existing row on date conflict."*
- **PRD Addendum 3.1** CSV Format:
  `date,record_type,flow_intensity,symptoms,note`
  with record types: `period_start`, `period_ongoing`, `period_end`, `note`.

#### Runtime Failure Scenario
1. External period tracking apps often export sparse logs. An imported CSV contains:
   - `2023-05-01,period_start,MEDIUM,,`
   - `2023-05-05,period_end,LIGHT,,`
   *(Days 2023-05-02, 2023-05-03, 2023-05-04 are omitted by the third-party exporter).*
2. Developer A builds `HistoricalImportParser` following AD-12. It inserts exactly two rows into `period_logs`: `2023-05-01` and `2023-05-05`.
3. Developer B builds `CalculateCyclePredictionUseCase` following AD-11's rule: *"A period span is considered contiguous if consecutive logged days have no gap > 1 day."*
4. Because the gap between May 1 and May 5 is 3 days ($> 1$), `CalculateCyclePredictionUseCase` interprets this as **two separate 1-day periods**! Cycle length between them is 4 days, which is tagged as an anomaly ($< 18$ days).
5. Even when CSV exports have `period_ongoing` logs with a 1-day missed log (e.g. May 1, May 3, May 4):
   - Unit B's contiguity rule bridges May 1 and May 3 across May 2, rendering a continuous 4-day pill bar on the Calendar.
   - But Unit A never inserted a row for May 2 in `period_logs`!
   - When the user taps May 2 on the calendar, `DailyEntryBottomSheet` queries `period_logs` for `2023-05-02`, finds nothing, and displays "Period Active: OFF", directly contradicting the red pill bar drawn right beneath the user's finger!

#### Required Architectural Fix
- **Amend AD-11 & AD-12:** 
  1. Define explicit import expansion semantics: If an imported CSV record contains `period_start` and `period_end` markers with omitted intermediate dates, `ImportHistoricalDataUseCase` MUST interpolate synthetic intermediate days into `period_logs` with default flow `MEDIUM`.
  2. Mandate canonical normalization of `flowIntensity` strings (uppercase `SPOTTING`, `LIGHT`, `MEDIUM`, `HEAVY` with fallback to `MEDIUM` if absent or unrecognized).
  3. Reconcile `isConfirmed`: Clarify that `period_logs` in SQLite stores *only* confirmed user/imported logs (`isConfirmed = true`); projected future spans are strictly dynamic domain computations (`isProjected = true` in `PeriodSpan`) and MUST NOT be written to `period_logs`.

---

### Attack 4: `DailyEntryDao` vs. `PeriodLogDao`
**Category:** Entity Dual-Ownership & Desynchronized Deletion Lifecycle  
**Severity:** **HIGH**  
**Units in Conflict:**
- Unit A: `data/dao/DailyEntryDao.kt` + `data/entity/DailyEntryEntity.kt`
- Unit B: `data/dao/PeriodLogDao.kt` + `data/entity/PeriodLogEntity.kt`

#### The Divergence Mechanism
- `daily_entries`: `@PrimaryKey val date: String` (`YYYY-MM-DD`).
- `period_logs`: `@PrimaryKey(autoGenerate = true) val id: Long = 0`, `@Index(value = ["date"], unique = true) val date: String`.
- **AD-7** mandates: *"Child database entities MUST declare explicit @ForeignKey constraints with onDelete = ForeignKey.CASCADE and create an index on foreign key columns."*
- **AD-10** mandates: *"DailyEntry / PeriodLog (Notes domain)... MUST remain strictly decoupled... Any future cross-domain view... MUST use a read-only projection/adapter."*

#### Runtime Failure Scenario
1. Both entities model data for the identical physical concept: a single calendar day (`YYYY-MM-DD`). However, neither is a child of the other under AD-7. There is zero foreign key linkage between `daily_entries` and `period_logs`.
2. Developer A writes `DeleteDailyEntryUseCase(date)` which invokes `dailyEntryDao.deleteByDate(date)`.
3. Developer B writes `DailyEntryBottomSheet` and `CalendarViewModel`.
4. When the user taps "Clear Day" or deletes a daily journal entry, Developer A's UseCase purges the row from `daily_entries`. But `period_logs` still contains the active period record!
5. On the calendar grid, the period pill bar remains visible, but all symptoms and notes vanish. If the user then re-opens the day, toggles the period off, only `period_logs` is touched.
6. Furthermore, in `DailyEntryEntity`, `symptoms: List<String>` requires a Room `@TypeConverter`. The spine does not specify the serialization format (JSON array vs. semicolon-delimited CSV). If Developer A uses JSON serialization (`["cramps","headache"]`) while Developer B's import parser (AD-12) writes raw semicolon strings (`cramps;headache`), loading `daily_entries` throws an unhandled JSON parsing exception at runtime.

#### Required Architectural Fix
- **Amend AD-7 & AD-9:**
  1. Mandate an explicit atomic aggregate UseCase (`ClearDateRecordUseCase`) or Room transaction that cascades day-level deletions across both `daily_entries` and `period_logs`.
  2. Mandate the canonical Room `@TypeConverter` for `symptoms`: store as JSON array `["item1","item2"]` using `org.json.JSONArray`, and require `HistoricalImportParser` to transform CSV semicolon-separated tokens into standard JSON arrays before database insertion.

---

### Attack 5: `MainActivity` vs. `PasscodeAuthFragment` / `SettingsFragment`
**Category:** Cold-Start Flash & Warm-Resume Lockout Interception  
**Severity:** **MEDIUM-HIGH**  
**Units in Conflict:**
- Unit A: `MainActivity.kt` + `res/navigation/nav_graph.xml`
- Unit B: `presentation/ui/auth/PasscodeAuthFragment.kt` + `presentation/ui/settings/SettingsFragment.kt`

#### The Divergence Mechanism
- **AD-13** mandates: *"passcodeAuthFragment MUST remain nav_graph startDestination and route to calendarFragment (MyNotes landing view) when unlocked or when optional passcode lock is disabled. MainActivity hosts the 3-tab BottomNavigationView... and MUST hide it via addOnDestinationChangedListener on auth, setup, and detail destinations..."*

#### Runtime Failure Scenario
1. In `res/navigation/nav_graph.xml`, `app:startDestination="@id/passcodeAuthFragment"` is statically set.
2. Developer B builds the passcode toggle in `SettingsFragment` (Passcode Lock: Disabled).
3. On every subsequent cold start, `MainActivity` loads `nav_graph.xml`. Because `passcodeAuthFragment` is the static `startDestination`, Android inflates and renders `PasscodeAuthFragment` for 1-2 frames before its `onCreateView()` / `onViewCreated()` can check `isPasscodeEnabled`, discover it is `false`, and navigate to `calendarFragment`.
4. This produces a **jarring UI flicker/flash** on every cold launch.
5. Furthermore, when `PasscodeAuthFragment` calls `navController.navigate(R.id.action_passcode_to_calendar)`, if it pops the backstack with `popUpTo(R.id.passcodeAuthFragment, inclusive = true)`, Jetpack Navigation 2.6.0 will either re-create the root destination or leave the backstack in an illegal state when the start destination is popped.
6. **Warm-Resume Hazard:** AD-13 specifies nothing about warm-resume locking. If Developer B enforces warm resume by navigating to `passcodeAuthFragment` in `onStart()`, any ongoing system file-picker intent (e.g. Storage Access Framework `ActivityResultLauncher` during database backup restore) is killed or intercepted, and unlocking routes the user to `calendarFragment`, completely destroying the user's restore flow.

#### Required Architectural Fix
- **Amend AD-13:** Adopt programmatic `navInflater` dynamic graph initialization in `MainActivity.onCreate()` (guarded by `savedInstanceState == null`):
  ```kotlin
  val graph = navController.navInflater.inflate(R.navigation.nav_graph)
  graph.setStartDestination(if (isPasscodeLockEnabled) R.id.passcodeAuthFragment else R.id.calendarFragment)
  navController.graph = graph
  ```
  Explicitly exempt in-app system file pickers (`SAF / OpenDocument`) from warm-resume lockouts.

---

### Attack 6: `AppDatabase` Migration (v4 -> v5) vs. `AppModule.kt` Builder
**Category:** Migration Contradiction & Missing Historical Room Schemas  
**Severity:** **HIGH**  
**Units in Conflict:**
- Unit A: `data/db/AppDatabase.kt` + `data/db/migration/Migration4To5.kt`
- Unit B: `di/AppModule.kt` (Room database builder)

#### The Divergence Mechanism
- Current `AppDatabase.kt` has `version = 4, exportSchema = false`.
- Current `AppModule.kt` lines 69 & 87-88 state:
  ```kotlin
  .fallbackToDestructiveMigration()
  // The main database builder above KEEPS `fallbackToDestructiveMigration()`
  // (project-context rule; do not "clean it up" here).
  ```
- **AD-9** states: *"daily_entries and period_logs MUST reside in the unified AppDatabase (version = 5+, exportSchema = true). fallbackToDestructiveMigration() is prohibited on AppDatabase; every schema increment MUST provide an explicit Room Migration(old, new)."*

#### Runtime Failure Scenario
1. Developer A implements `Migration4To5.kt` and bumps `AppDatabase` to `version = 5, exportSchema = true`.
2. Developer B sees the strict existing comment in `AppModule.kt` (*"project-context rule; do not 'clean it up' here"*) and leaves `.fallbackToDestructiveMigration()` intact.
3. If any discrepancy exists between the SQL executed in `Migration4To5` and the KSP-generated Room schema hash (e.g. column nullability, index naming, or table collate), Room triggers `fallbackToDestructiveMigration()`, **instantly and permanently destroying all existing user meal logs, food items, recipes, and user goals**!
4. Conversely, because `exportSchema` was previously `false`, `app/schemas` contains zero schema files for `AppDatabase` versions 1, 2, 3, or 4 (only `FoodCatalogDatabase/1.json` exists). Any attempt to write automated `MigrationTestHelper` tests for `Migration(4, 5)` fails to compile because baseline version 4 schema does not exist on disk!

#### Required Architectural Fix
- **Amend AD-9:**
  1. Authoritatively state that the comment in `AppModule.kt` is superseded for v5+: `fallbackToDestructiveMigration()` MUST be removed from `AppDatabase` builder once `Migration(4, 5)` is registered.
  2. Provide explicit SQL `CREATE TABLE IF NOT EXISTS daily_entries (...)` and `CREATE TABLE IF NOT EXISTS period_logs (...)` within `Migration4To5`.
  3. Formally document that version 4 schema baseline must be extracted via Room's manual schema generation or SQLite inspect to seed `app/schemas/.../4.json` before `MigrationTestHelper` test execution.

---

### Attack 7: `CalendarViewModel` vs. `CalculateCyclePredictionUseCase`
**Category:** Prediction Horizon Underspecification & Active Bleeding State  
**Severity:** **MEDIUM**  
**Units in Conflict:**
- Unit A: `presentation/viewmodel/CalendarViewModel.kt` (Multi-month pagination)
- Unit B: `domain/usecase/CalculateCyclePredictionUseCase.kt` (Rolling average engine)

#### The Divergence Mechanism
- **FR-1** allows users to paginate forward through future months.
- **FR-2** mandates rendering projected future period spans.
- **FR-9** defines the math for *"Next predicted start date"* ($N+1$).
- **AD-11** binds the cycle prediction UseCase.

#### Runtime Failure Scenario
1. The user paginates 3 months forward into the future on the calendar grid.
2. Developer A's `CalendarViewModel` asks `CalculateCyclePredictionUseCase` for projected period spans for the displayed month.
3. Developer B implemented `CalculateCyclePredictionUseCase` strictly adhering to FR-9 and AD-11, which only computes the **single next cycle** ($N+1$).
4. **Result:** When viewing the next month, the projected pill bar appears. When paginating two or three months forward, the calendar is completely blank, confusing the user.
5. **Active Bleeding Ambiguity:** If a user logs Day 1 of a period today, `PeriodSpan` requires `startDate` and `endDate`. But the user is currently menstruating—`endDate` is unknown. Does `CalculateCyclePredictionUseCase` treat the ongoing span as open-ended, project its end date using the 5-day baseline, or exclude it from cycle length math? AD-11 is silent, leading to conflicting `endDate` representations (e.g., `null` vs. `startDate + baselineDuration`).

#### Required Architectural Fix
- **Amend AD-11:**
  1. Specify the projection horizon: `CalculateCyclePredictionUseCase` must iteratively project future cycles up to **90 days (or 3 cycles)** beyond the last confirmed period span.
  2. Specify ongoing span semantics: A period span whose last logged day is $\le 1$ day from today is marked `isOngoing = true`; its projected end date equals `startDate + predictedBleedingDuration` until a gap $> 1$ day closes the span.

---

## 3. Summary of Identified Vulnerabilities

| Attack # | Conflicting Units | Governing ADs | Severity | Failure Mode |
|---|---|---|---|---|
| **Attack 1** | `DatabaseBackupManager` vs. `CycleConfigPreferences` | AD-9, AD-11, Deferred 1 | **CRITICAL** | Split-brain backup: cycle baselines and anomaly overrides wiped on restore. |
| **Attack 2** | `CalendarViewModel` vs. `DailyEntryViewModel` | AD-2, AD-5, AD-6 | **HIGH** | Stale UI: synchronous Room calls leave calendar grid unaware of daily sheet edits. |
| **Attack 3** | `HistoricalImportUseCase` vs. `CalculateCyclePredictionUseCase` | AD-11, AD-12, FR-11 | **HIGH** | Sparse CSV dates split periods into 1-day anomalies; period pill drawn over dates marked "OFF". |
| **Attack 4** | `DailyEntryDao` vs. `PeriodLogDao` | AD-7, AD-9, AD-10 | **HIGH** | Desynchronized lifecycles: deleting daily entry leaves period log orphan; type converter JSON/CSV crash. |
| **Attack 5** | `MainActivity` vs. `PasscodeAuthFragment` | AD-13 | **MEDIUM-HIGH** | Jarring cold-start flash when passcode disabled; warm-resume lockout clobbers file-picker callbacks. |
| **Attack 6** | `AppDatabase` Migration vs. `AppModule.kt` Builder | AD-9, AD-2 | **HIGH** | Accidental catastrophic wipe if `fallbackToDestructiveMigration()` is retained; missing v1-v4 schemas. |
| **Attack 7** | `CalendarViewModel` vs. `CalculateCyclePredictionUseCase` | AD-11, FR-1, FR-9 | **MEDIUM** | Future calendar months show no predictions; undefined handling of ongoing menstruation spans. |

---

## 4. Concrete Action Plan to Pass Architecture Review Gate

To close all 7 adversarial holes, update [`ARCHITECTURE-SPINE.md`](file:///c:/Users/Xenae/Documents/source/repos/AndroidStudioProjects/MyFoodTracker/_bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md) with the following tightened rules:

1. **Tighten AD-2 (Reactive Observation vs. Synchronous Mutation):**  
   Room DAOs observed by ViewModels (`CalendarViewModel`, `DashboardViewModel`) MUST return `LiveData<T>` for automatic UI invalidation. Direct write operations (`insert`, `update`, `delete`) remain synchronous on the main thread via `allowMainThreadQueries()`.
2. **Tighten AD-9 (Backup Atomicity & AppModule Alignment):**  
   Explicitly revoke `fallbackToDestructiveMigration()` in `AppModule.kt` for v5+. Either package `meals_database` and `cycle_prefs.json` into an atomic backup archive, or move `cycle_configuration` into `AppDatabase` v5.
3. **Tighten AD-11 (Prediction Horizon, Anomaly Keying & Ongoing Spans):**  
   Define iterative projection up to 90 days. Define `SharedPreferences` anomaly key format: `anomaly_override_{cycleStartDate}` (`YYYY-MM-DD`). Define ongoing span handling (`isOngoing = true`).
4. **Tighten AD-12 (Import Density, Flow Normalization & Symptom Serialization):**  
   Mandate uppercase flow intensity normalization. Mandate intermediate date interpolation for sparse `period_start` / `period_end` CSV rows. Mandate JSON array serialization for `symptoms` across both Room entities and imported records.
5. **Tighten AD-13 (Dynamic Navigation Start Destination & SAF Exemption):**  
   Replace static XML start destination with programmatic `navInflater` in `MainActivity.onCreate()` (Pattern A). Add lifecycle exemption for system file pickers (`OpenDocument` / `CreateDocument`).
