---
name: MyFoodTracker (MyNotes)
title: "MyNotes (MyFoodTracker) Architecture Spine"
type: architecture-spine
purpose: build-substrate
altitude: feature
paradigm: Clean Architecture + MVVM
scope: MyNotes (formerly MyFoodTracker) Android Client Application
status: final
created: 2026-09-06
updated: 2026-12-15
binds: [FR-1, FR-2, FR-3, FR-4, FR-5, FR-6, FR-7, FR-8, FR-9, FR-10, FR-11, FR-12, FR-13, FR-14, NFR-1, NFR-2, NFR-3, NFR-4]
sources:
  - _bmad-output/archive/prd-archive-MyFoodTracker-2026-08-08/prd.md
  - _bmad-output/archive/prd-archive-MyFoodTracker-2026-08-08/addendum.md
  - _bmad-output/initiative-mynotes/prd-MyFoodTracker-2026-10-31/prd-MyFoodTracker-2026-10-31.md
  - _bmad-output/initiative-mynotes/prd-MyFoodTracker-2026-10-31/addendum.md
  - _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md
  - _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md
  - _bmad-output/project-context.md
companions: []
---

# Architecture Spine — MyNotes (MyFoodTracker)

## Design Paradigm

MyNotes enforces a strict **Clean Architecture + MVVM (Model-View-ViewModel)** paradigm across three decoupled packages: `presentation`, `domain`, and `data`, with **Notes/Cycle** as the primary landing domain and **Nutrition** isolated as a secondary domain.

```mermaid
graph TD
    subgraph Presentation Layer [presentation]
        Nav[MainActivity + 3-Tab BottomNav] -->|hosts| CalUI[Calendar / DailySheet / Settings]
        Nav -->|hosts| NutUI[Nutrition Dashboard / Search / Recipes]
        CalUI -->|observes LiveData| CalVM[Notes / Calendar ViewModels]
        NutUI -->|observes LiveData| NutVM[Nutrition ViewModels]
        CalVM -->|invokes| CalUC[Notes / Cycle / Import UseCases]
        NutVM -->|invokes| NutUC[Nutrition UseCases]
    end

    subgraph Domain Layer [domain]
        CalUC -->|uses| NotesRepo[Notes / Period Repository Interfaces]
        NutUC -->|uses| NutRepo[Meal / Food / Water / Recipe Interfaces]
        CalUC -->|operates on| NotesModel[DailyEntry / PeriodSpan / CyclePrediction]
        NutUC -->|operates on| NutModel[MealEntry / FoodItem / Recipe]
    end

    subgraph Data Layer [data]
        NotesRepoImpl[Notes / Period RepoImpl] .->|implements| NotesRepo
        NutRepoImpl[Nutrition RepoImpl] .->|implements| NutRepo
        NotesRepoImpl -->|queries| NotesDAO[DailyEntryDao / PeriodLogDao]
        NutRepoImpl -->|queries| NutDAO[MealDao / WaterLogDao / RecipeDao]
        NutRepoImpl -->|FTS5 query| CatDAO[FoodCatalogDao]
        NotesDAO --> AppDB[(AppDatabase v5+ SQLite)]
        NutDAO --> AppDB
        CatDAO -->|BundledSQLiteDriver| CatDB[(FoodCatalogDatabase SQLite)]
    end

    style Domain Layer fill:#e1f5fe,stroke:#0288d1,stroke-width:2px
    style Presentation Layer fill:#e8f5e9,stroke:#2e7d32,stroke-width:1px
    style Data Layer fill:#fff3e0,stroke:#e65100,stroke-width:1px
```

- **`domain/`**: Pure Kotlin business rules. Contains domain models, repository interfaces, UseCases, and cycle prediction math. Zero dependencies on Android frameworks (`android.*`), Room, or UI libraries.
- **`data/`**: Data access and infrastructure. Implements repository interfaces, defines Room Entities, DAOs, explicit Room migrations, `SharedPreferences` stores, CSV/JSON import/export, and SQLite FTS5 catalog search. Maps database entities to domain models via private extensions.
- **`presentation/`**: User interface and state presentation. Houses `MainActivity` (3-tab `BottomNavigationView` + auth gate), Fragments, View Binding layout wiring, ViewModels, and Koin state injection.

---

## Invariants & Rules

### AD-1 — Clean Architecture Layer Boundaries [ADOPTED]
- **Binds:** `all` packages
- **Prevents:** Circular dependencies, UI coupling to database schemas, or Android framework leaking into core domain logic.
- **Rule:** The `domain` package MUST NOT import any Android or Room classes. `presentation` MUST never depend directly on `data/` implementations, `data/` IO managers (`DatabaseBackupManager`, `HistoricalImportFileReader`, `LogExportFileWriter`), or Room Entities.
- **Pragmatic Repository Seam Amendment (2026-12-15):** ViewModels in `presentation/` MAY inject `domain/repository/*` interfaces (and narrow `domain/` IO port interfaces) directly for trivial single-call reads/writes. Reserve `domain/usecase/` classes for multi-repository coordination, domain math, or non-trivial business rules. `presentation/ui/` Fragments MUST NOT inject `data/` classes directly or run IO orchestration.

### AD-2 — Synchronous Room Database Access [ADOPTED]
- **Binds:** `data/` DAOs, Room database builder
- **Prevents:** Race conditions and unnecessary coroutine overhead for instant local DB operations.
- **Rule:** Database queries and ViewModel updates operate synchronously on the main thread using `.allowMainThreadQueries()` in the Room DB builder. Coroutines/`suspend` functions are prohibited for local Room DAO access unless refactoring the underlying builder. Reactive Room `LiveData<T>` DAO return types are permitted so `CalendarViewModel` automatically observes edits made in `DailyEntryBottomSheet`. Heavy batch file parsing/imports (AD-12) MUST still execute off the main thread (`Dispatchers.IO` / background executor) to prevent ANRs.
- **Simplification amendment (2026-12-09):** `MealRepository` write methods return `Unit` instead of running discarded post-write `SELECT` queries; `LogRecipeUseCase` batches ingredient inserts via a single `@Transaction` (`logFoodEntries`), and whole-table Kotlin scans are replaced by targeted SQL queries (recipe by ID, SQL `GROUP BY` food frequency boost, and date-bounded export queries).
- **Room 3 amendment (Story 3.1):** Room 3.x rejects blocking DAO functions only in non-Android (KMP) source sets; this Android-only module keeps synchronous DAOs legally. `allowMainThreadQueries()` is still honored. The main `meals_database` (`AppDatabase`) keeps the default `AndroidSQLiteDriver` (framework SQLite); only `FoodCatalogDatabase` sets `BundledSQLiteDriver()` because only it needs FTS5.

### AD-3 — Domain Model Decoupling & Extensions [ADOPTED]
- **Binds:** `data/repository/`, `domain/model/`
- **Prevents:** Database annotations (`@Entity`, `@ColumnInfo`) or schema changes polluting UI view state and business logic.
- **Rule:** Repositories must map Room Entities to pure Domain Models using private mapper extensions before returning data. Room Entities must never be exposed beyond the `data/` package boundary.

### AD-4 — UseCase Factory Pattern (`operator fun invoke`) [ADOPTED]
- **Binds:** `domain/usecase/`
- **Prevents:** Monolithic service classes and messy invocation syntax.
- **Rule:** Every UseCase MUST be defined as a single-purpose class exposing `operator fun invoke()`. UseCases must be registered in Koin as `factory` bindings.
- **Pragmatic UseCase Amendment (2026-12-15):** Create a UseCase only when it owns non-trivial business logic, domain math, validation, or multi-repository orchestration (e.g., `SearchFoodUseCase`, `LogFoodEntryUseCase`, `PredictCyclesUseCase`). Do NOT create 1-line pass-through UseCases that forward a single repository method; ViewModels should cross the `domain/repository/*` seam directly.

### AD-5 — Fragment View Binding Lifecycle Safety [ADOPTED]
- **Binds:** `presentation/ui/` Fragments
- **Prevents:** Memory leaks when Fragments outlive their view hierarchies.
- **Rule:** All Fragments utilizing View Binding MUST clear their backing binding field (`_binding = null`) in `onDestroyView()`. `LiveData` MUST always be observed using `viewLifecycleOwner`.

### AD-6 — Centralized Koin DI Registration [ADOPTED]
- **Binds:** `di/AppModule.kt`, `MainApplication.kt`
- **Prevents:** Scattered dependency declarations making DI tracking difficult.
- **Rule:** All Koin DI declarations MUST reside centrally in `AppModule.kt`: `single` for Data Repositories, `SharedPreferences` wrappers (`CyclePreferencesStore`), and Room DBs, `factory` for UseCases, and `viewModel` for ViewModels (injected via `by viewModel()`).
- **Lifecycle exception:** `PendingRestoreApplier` in `MainApplication.kt` is instantiated directly before `startKoin` because staged DB file swaps must run before Room opens `meals_database`.

### AD-7 — Cascade Deletes & SQLite Foreign Key Constraints [ADOPTED]
- **Binds:** `data/entity/`, `data/db/`
- **Prevents:** Orphaned child records in local logs when parent foods/recipes/users are deleted.
- **Rule:** Child database entities MUST declare explicit `@ForeignKey` constraints with `onDelete = ForeignKey.CASCADE` and create an index on foreign key columns.

### AD-8 — SQLite FTS5 Search & Autocomplete Engine [ADOPTED]
- **Binds:** `data/dao/FoodCatalogDao.kt`, `data/db/FoodCatalogDatabase.kt`
- **Prevents:** High latency (`> 50ms`) full-table `LIKE` search scans on 50k+ food items.
- **Rule:** Offline food autocomplete MUST use the Room `@Fts5` annotation with `contentEntity` auto-sync (Room-generated `room_fts_content_sync_*` triggers; never write to the FTS table directly — all writes go through `catalog_foods`). Prefix matching is per-term (`"term"*`); FTS5 is only available via `BundledSQLiteDriver` (`androidx.sqlite:sqlite-bundled`) because platform SQLite is not compiled with FTS5.
- **Implemented (Story 3.1):** separate `food_catalog` database (read-only bundled content must not share `meals_database` version bumps, which would risk user data), `catalog_`-prefixed tables, `catalog_foods.id INTEGER AUTOINCREMENT` as FTS `content_rowid`, seed asset `app/src/main/assets/databases/food_catalog.db` (50,500 USDA FDC foods) loaded via `createFromAsset`, schema export `app/schemas/com.example.mynotes.data.db.FoodCatalogDatabase/1.json`.

### AD-9 — Unified `AppDatabase` & Non-Destructive Schema Migrations
- **Binds:** `data/db/AppDatabase.kt`, `di/AppModule.kt`, `data/backup/DatabaseBackupManager.kt`, `domain/usecase/BackupDatabaseUseCase.kt`
- **Prevents:** Wiping user meal, profile, journal, or period records on app updates, and split-brain backup/restore validation failures.
- **Rule:** `daily_entries` and `period_logs` MUST reside in the unified `AppDatabase` (`version = 5+`, `exportSchema = true`). `fallbackToDestructiveMigration()` MUST be removed from `AppModule.kt` for `AppDatabase`; every schema increment MUST provide an explicit Room `Migration(old, new)` (capturing baseline `AppDatabase/4.json` before bumping to v5 so `MigrationTestHelper` can verify `Migration(4, 5)`). `DailyEntryEntity.symptoms` (`List<String>`) MUST use a Room `@TypeConverter` serializing as a JSON array string (`org.json.JSONArray`). `daily_entries` and `period_logs` are single-profile (no multi-user `userId` foreign key). `DatabaseBackupManager` snapshots/restores `AppDatabase` atomically, and `BackupDatabaseUseCase` (`EXPECTED_USER_VERSION`, `REQUIRED_TABLES`) MUST be updated in lockstep with every `AppDatabase` schema bump.

### AD-10 — Dual-Domain Isolation via Read-Only Projection
- **Binds:** `domain/`, `data/`, `presentation/`
- **Prevents:** Notes/Calendar changes breaking Nutrition tracking, or premature polymorphic `Note` abstractions coupling `MealEntry` and `DailyEntry`.
- **Rule:** `DailyEntry` / `PeriodLog` (Notes domain) and `MealEntry` / `FoodItem` / `Recipe` / `WaterLog` (Nutrition domain) MUST remain strictly decoupled in `domain/` and `data/`. Existing Nutrition DAOs, entities, UseCases, and UI MUST NOT be modified to accommodate Notes features. Any future cross-domain view (e.g., mixed calendar or "meals today" summary) MUST use a read-only projection/adapter over existing repositories.

### AD-11 — Single Cycle Prediction UseCase & `SharedPreferences` Config
- **Binds:** `domain/usecase/`, `data/local/CyclePreferencesStore.kt`, `presentation/ui/calendar/`, `presentation/ui/settings/`
- **Prevents:** Divergent `PeriodSpan` grouping, inconsistent anomaly thresholds, or conflicting rolling-average math across Calendar, Daily Sheet, and Settings.
- **Rule:** Contiguous `PeriodSpan` reconstruction (gap `<= 1` day; bridged gap days render in the calendar pill while `DailyEntryBottomSheet` reflects actual `period_logs` rows), anomaly filtering (`< 18` or `> 60` days), and rolling-average projection (28/5 cold-start, 3–6 cycle rolling average) MUST live in a single `domain/usecase/` UseCase (extracting a pure-Kotlin helper only if multiple UseCases share it) — never duplicated in ViewModels, Fragments, or DAOs. Calendar status dots (max 3 per cell) MUST use deterministic priority: `Symptoms (amber) > Mood (purple/blue) > Wellness/Energy/Sleep (green) > Freeform-only (neutral)`. User-configurable baseline lengths and per-cycle anomaly-inclusion overrides MUST be stored in `CyclePreferencesStore` (`SharedPreferences`, outside `DatabaseBackupManager` scope for v1); on DB restore, stale anomaly overrides whose cycle start dates no longer exist in `period_logs` are ignored/pruned.

### AD-12 — Atomic Historical Import & Date-Level Merge
- **Binds:** `domain/usecase/`, `data/export/`, `data/repository/`, `data/dao/`
- **Prevents:** Partial imports on malformed files, ANRs on large files, shattered sparse `period_start`/`period_end` spans, or silent loss of existing journal notes on re-import.
- **Rule:** Historical CSV/JSON import MUST parse and validate all rows off the main thread (`Dispatchers.IO`) before writing, expand paired `period_start` → `period_end` ranges (without explicit `period_ongoing` rows) into daily `PeriodLogEntity` rows (`MEDIUM` default flow), and commit in a single atomic Room `@Transaction` using date-level merge (`YYYY-MM-DD`): for `daily_entries`, append differing non-empty `freeformNote` values (newline-separated), union `symptoms`, and keep existing non-null `mood`/`energyLevel`/`sleepQuality`; for `period_logs`, keep the existing row on date conflict.

### AD-13 — Auth Gate & 3-Tab Bottom Navigation
- **Binds:** `MainActivity.kt`, `res/navigation/nav_graph.xml`, `presentation/ui/auth/`
- **Prevents:** Bypassing the optional passcode lock via bottom-nav tabs, or landing on Nutrition instead of Calendar.
- **Rule:** `passcodeAuthFragment` MUST remain `nav_graph` `startDestination` and route to `calendarFragment` (MyNotes landing view) when unlocked or when optional App Lock is disabled. Authentication uses AndroidX `BiometricPrompt` (`BIOMETRIC_WEAK | DEVICE_CREDENTIAL`, `androidx.biometric:biometric:1.1.0` strictly in `presentation/ui/`, keeping `domain/` pure Kotlin) with immediate `BiometricPrompt` confirmation on `ON -> OFF` in Settings and self-healing fallback if OS credentials are removed. `MainActivity` is locked to portrait orientation, hosts the 3-tab `BottomNavigationView` (`Calendar`, `Nutrition` → `dashboardFragment`, `Settings` → `settingsFragment`), and MUST hide it via `addOnDestinationChangedListener` on auth and detail destinations (`passcodeAuthFragment`, `recipeListFragment`, `recipeBuilderFragment`). `AppBarConfiguration` marks `{passcodeAuthFragment, calendarFragment, dashboardFragment, settingsFragment}` as top-level.

---

## Operational & Environmental Envelope

- **Runtime & Distribution:** 100% offline, single-device Android APK (Min SDK 35, Target SDK 36). Zero backend servers, zero network permissions/API calls, zero analytics/telemetry SDKs.
- **Data Residency & Recovery:** All user data lives on-device in `AppDatabase` (`meals_database`) and `SharedPreferences`. Recovery is user-initiated via local SQLite backup/restore (`DatabaseBackupManager`) and CSV/TXT/JSON export/import.

---

## Consistency Conventions

| Concern | Convention |
| --- | --- |
| **Naming** | Layouts: `activity_*`, `fragment_*`, `item_*`. View IDs: `snake_case` (e.g. `@+id/button_add_water`). ViewModels: `*ViewModel`. UseCases: `*UseCase`. Repositories: `*Repository` (interface), `*RepositoryImpl` (implementation). |
| **Data & Formats** | Primary keys: `TEXT` UUID, `INTEGER` autoincrement, or `YYYY-MM-DD` ISO date (`daily_entries`). Dates: `YYYY-MM-DD` ISO string. Quantities: `REAL` (grams/milliliters). Macro readouts: `fontFeatureSettings = "tnum"` (tabular figures). |
| **State & Errors** | ViewModel exposes `LiveData<ViewState>`. Data layer exceptions are mapped to domain-specific sealed result classes (`Resource.Success`, `Resource.Error`). |
| **Testing** | Mock repository interfaces for ViewModel/UseCase tests (`testDebugUnitTest`). DAO & Migration integration tests run in `androidTest` using `Room.inMemoryDatabaseBuilder()` / `MigrationTestHelper`. No emulator execution in automated agent runs. |

---

## Stack (Verified & Pinned Seed)

| Technology / Library | Version | Role |
| --- | --- | --- |
| **Android SDK** | Target 36, Min 35 | Target Android runtime platform (Java 11 compatibility) |
| **Android Gradle Plugin (AGP)** | 9.2.1 | Build tool & packaging |
| **Koin** | 3.5.6 | Dependency Injection framework |
| **Room Database** | 3.0.3 (`androidx.room3`, KSP 2.2.10-2.0.2) + `androidx.sqlite:sqlite-bundled` 2.7.1 | SQLite local ORM & persistence engine; bundled driver provides FTS5 |
| **Jetpack Navigation** | 2.6.0 | Fragment-based screen navigation & argument passing |
| **Material Components** | 1.10.0 | Material Design 3 UI component system & BottomNavigationView |
| **AppCompat** | 1.6.1 | Android backward compatibility layer |

---

## Structural Seed

```text
app/src/main/java/com/example/mynotes/
├── MainActivity.kt                        # 3-tab BottomNavigationView + destination visibility gate
├── MainApplication.kt
├── data/
│   ├── backup/                            # DatabaseBackupManager, PendingRestoreApplier, RecipeIngredientLinkRemapper
│   ├── dao/                               # FoodCatalogDao, UserProfileDao, DailyEntryDao (new), PeriodLogDao (new)
│   ├── db/                                # AppDatabase (v5+ + Migration(4,5)), FoodCatalogDatabase, Nutrition DAOs/Entities
│   ├── entity/                            # UserProfileEntity, Catalog* entities, DailyEntryEntity (new), PeriodLogEntity (new)
│   ├── export/                            # LogExportFileWriter, HistoricalImportParser (new)
│   ├── local/                             # SharedPrefs stores (session, passcode_lock_enabled, cycle config)
│   └── repository/                        # Nutrition RepoImpls + Notes/Period RepoImpls (new)
├── domain/
│   ├── model/                             # Nutrition models + DailyEntry, PeriodLog, PeriodSpan, CyclePrediction (new)
│   ├── repository/                        # Nutrition interfaces + DailyEntryRepository, PeriodRepository (new)
│   └── usecase/                           # Nutrition UseCases + DailyEntry / CyclePrediction / HistoricalImport UseCases (new)
├── presentation/
│   ├── ui/
│   │   ├── auth/                          # PasscodeAuthFragment (BiometricPrompt)
│   │   ├── calendar/                      # CalendarFragment (new landing), DailyEntryBottomSheet (new)
│   │   ├── dashboard/                     # DashboardFragment (Nutrition tab)
│   │   ├── recipe/                        # RecipeListFragment, RecipeBuilderFragment
│   │   ├── search/                        # FoodSearchBottomSheet, CreateCustomFoodDialogFragment
│   │   └── settings/                      # SettingsFragment (3rd tab: cycle baseline, backup/restore, import/export)
│   └── viewmodel/                         # Nutrition ViewModels + CalendarViewModel, DailyEntryViewModel (new)
└── di/
    └── AppModule.kt                       # Centralized Koin DI registration
```

---

## Capability → Architecture Map

| Capability / Requirement | Lives in | Governed by |
| --- | --- | --- |
| **FR-1, FR-2, FR-3: Month Calendar, Period Pill Bars & Status Dots** | `presentation/ui/calendar/`, `presentation/viewmodel/CalendarViewModel.kt` | AD-1, AD-5, AD-11, AD-13 |
| **FR-4, FR-5, FR-6, FR-7: Daily Entry Sheet, Period Toggle, Chips & Freeform Note** | `presentation/ui/calendar/`, `data/dao/DailyEntryDao.kt`, `data/dao/PeriodLogDao.kt` | AD-2, AD-3, AD-4, AD-9 |
| **FR-8, FR-9, FR-10: Cycle Baseline, Rolling Average & Anomaly Filtering** | `domain/usecase/`, `data/local/` | AD-1, AD-4, AD-11 |
| **FR-11: Flat Format Historical Data Import (CSV/JSON)** | `data/export/`, `domain/usecase/`, `presentation/ui/settings/` | AD-2, AD-9, AD-12 |
| **FR-12: Unified Offline Backup & Restore** | `data/backup/DatabaseBackupManager.kt`, `presentation/ui/settings/` | AD-9 |
| **FR-13, FR-14: 3-Tab Bottom Nav, Auth Gate & Nutrition Module Isolation** | `MainActivity.kt`, `res/navigation/nav_graph.xml`, `presentation/ui/dashboard/` | AD-10, AD-13 |

---

## Deferred

1. **DB-Backed Cycle Settings & Anomaly Override Table**: Storing cycle baseline and anomaly-inclusion flags in Room (for automatic backup portability) is deferred until a future schema bump; `SharedPreferences` handles v1.
2. **Third-Party Binary Backup Reverse-Engineering**: Direct parsing of proprietary binary exports from external period apps is deferred to post-MVP; flat CSV/JSON import covers v1 migration.
3. **Self-Hosted / Automated Cloud Backup**: Nextcloud/WebDAV/Google Drive sync protocols are deferred to v2.
4. **Calendar Zooming & Rich-Text Notes**: Week/Year calendar heatmaps and Markdown/rich-text note formatting are deferred to v2.
5. **Camera OCR / On-Device AI & Health Connect Sync**: Deferred to future phases.
