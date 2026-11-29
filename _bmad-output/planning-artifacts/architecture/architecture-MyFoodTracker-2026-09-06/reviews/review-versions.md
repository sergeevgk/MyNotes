# Architecture Spine Review: Reality & Version Verification Gate

**Target:** `ARCHITECTURE-SPINE.md` (MyNotes / MyFoodTracker)  
**Reviewer:** Reality & Version Verification Reviewer (Architecture Spine Reviewer Gate)  
**Date:** 2026-11-13  
**Verdict:** **PASS WITH ADVISORIES** (Acceptable for Epic Breakdown with 2 High-Severity Implementation Advisories and 3 Low/Informational Advisories)

---

## 1. Executive Summary & Verdict

This review verifies every committed decision, library version, class name, and file path in `ARCHITECTURE-SPINE.md` against the live codebase:
- `gradle/libs.versions.toml`
- `app/build.gradle.kts`
- `app/src/main/java/com/example/myfoodtracker/data/db/AppDatabase.kt`
- `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt`
- `app/src/main/java/com/example/myfoodtracker/domain/usecase/BackupDatabaseUseCase.kt`
- All existing entity, DAO, repository, use-case, and UI classes.

### Verdict: PASS WITH ADVISORIES
The Architecture Spine is exceptionally faithful to the brownfield application. Every version listed in the Stack section perfectly matches `gradle/libs.versions.toml` and `app/build.gradle.kts`. Every existing file, package, class, DAO, and entity cited across the Structural Seed and Architectural Decisions matches the real repository.

However, two critical reality-check findings require explicit attention during Epic breakdown to avoid breaking builds or corrupting backups:
1. **Room Schema Baseline Gap for `Migration(4, 5)`:** `AppDatabase` is currently at `version = 4` with `exportSchema = false`. No schema JSON (`4.json`) exists in `app/schemas/`. Before implementing `version = 5` and writing `Migration(4, 5)` tests with `MigrationTestHelper`, schema 4 must be captured.
2. **Backup Validation Desynchronization:** `BackupDatabaseUseCase.kt` hardcodes `EXPECTED_USER_VERSION = 4` and `REQUIRED_TABLES` (7 tables). Bumping `AppDatabase` to version 5 and adding `daily_entries` and `period_logs` will cause `BackupDatabaseUseCase` to reject valid v5 backups unless updated in lockstep.

---

## 2. Stack & Version Verification Table

| Technology / Component | Architecture Spine Claim | Codebase Source (`libs.versions.toml` / `build.gradle.kts`) | Status | Notes |
| :--- | :--- | :--- | :--- | :--- |
| **Android SDK Target** | Target 36 | `app/build.gradle.kts`: `targetSdk = 36`, `compileSdk { version = release(36) { minorApiLevel = 1 } }` | **VERIFIED** | Exact match |
| **Android SDK Min** | Min 35 | `app/build.gradle.kts`: `minSdk = 35` | **VERIFIED** | Exact match |
| **Java Compatibility** | Java 11 | `app/build.gradle.kts`: `JavaVersion.VERSION_11` | **VERIFIED** | Exact match |
| **AGP (Android Gradle Plugin)** | 9.2.1 | `libs.versions.toml`: `agp = "9.2.1"`, `build.gradle.kts` alias | **VERIFIED** | Exact match |
| **Koin** | 3.5.6 | `libs.versions.toml`: `koin = "3.5.6"`, `libs.koin.android` | **VERIFIED** | Exact match |
| **Room Database** | 3.0.3 (`androidx.room3`) | `libs.versions.toml`: `room3 = "3.0.3"`, `libs.androidx.room3.*` | **VERIFIED** | Exact match. Verified all imports use `androidx.room3.*` |
| **KSP** | 2.2.10-2.0.2 | `libs.versions.toml`: `ksp = "2.2.10-2.0.2"` | **VERIFIED** | Exact match |
| **SQLite Driver (Bundled)** | `androidx.sqlite:sqlite-bundled` 2.7.1 | `libs.versions.toml`: `sqlite = "2.7.1"`, `libs.androidx.sqlite.bundled` | **VERIFIED** | Exact match; used by `FoodCatalogDatabase` |
| **Jetpack Navigation** | 2.6.0 | `libs.versions.toml`: `navigationFragmentKtx = "2.6.0"`, `navigationUiKtx = "2.6.0"` | **VERIFIED** | Exact match |
| **Material Components** | 1.10.0 | `libs.versions.toml`: `material = "1.10.0"` | **VERIFIED** | Exact match |
| **AppCompat** | 1.6.1 | `libs.versions.toml`: `appcompat = "1.6.1"` | **VERIFIED** | Exact match |

*Conclusion:* Stack version declarations are 100% accurate.

---

## 3. Structural Seed & File Reality Audit

Every file, directory, and package referenced in the Structural Seed was audited against `app/src/main/`:

| Path in Structural Seed | Reality in Codebase | Status | Details |
| :--- | :--- | :--- | :--- |
| `MainActivity.kt` | `app/src/main/java/com/example/myfoodtracker/MainActivity.kt` | **VERIFIED** | Existing host activity. BottomNav to be added. |
| `MainApplication.kt` | `app/src/main/java/com/example/myfoodtracker/MainApplication.kt` | **VERIFIED** | Existing Application entry point. |
| `data/backup/` | `DatabaseBackupManager.kt`, `PendingRestoreApplier.kt`, `RecipeIngredientLinkRemapper.kt` | **VERIFIED** | All 3 classes exist at this exact path. |
| `data/dao/` | `FoodCatalogDao.kt`, `UserProfileDao.kt`, `FtsQueryBuilder.kt` | **VERIFIED** | Existing DAOs exist here. `DailyEntryDao` & `PeriodLogDao` marked `(new)`. |
| `data/db/` | `AppDatabase.kt`, `FoodCatalogDatabase.kt`, `MealDao.kt`, `RecipeDao.kt`, `WaterLogDao.kt`, `FoodEntity.kt`, `MealEntryEntity.kt`, `RecipeEntity.kt`, `RecipeIngredientEntity.kt`, `WaterLogEntity.kt` | **VERIFIED** | Seed correctly notes `Nutrition DAOs/Entities` reside under `data/db/` for legacy reasons. |
| `data/entity/` | `UserProfileEntity.kt`, `UserDailyGoalEntity.kt`, `CatalogFoodEntity.kt`, `CatalogFoodFtsEntity.kt`, `CatalogFoodNutrientEntity.kt`, `CatalogFoodServingUnitEntity.kt` | **VERIFIED** | User & Catalog entities exist here. `DailyEntryEntity` & `PeriodLogEntity` marked `(new)`. |
| `data/export/` | `LogExportFileWriter.kt` | **VERIFIED** | Exists. `HistoricalImportParser` marked `(new)`. |
| `data/local/` | `SharedPrefsSessionStorage.kt`, `SharedPrefsPasscodeAttemptTracker.kt` | **VERIFIED** | Exists. Cycle config prefs marked `(new)`. |
| `data/repository/` | `FoodCatalogRepositoryImpl.kt`, `MealRepositoryImpl.kt`, `RecipeRepositoryImpl.kt`, `SessionRepositoryImpl.kt`, `UserRepositoryImpl.kt`, `WaterRepositoryImpl.kt` | **VERIFIED** | All 6 exist. Notes/Period repositories marked `(new)`. |
| `domain/model/` | 13 Nutrition/Profile/Backup domain models | **VERIFIED** | All exist. `DailyEntry`, `PeriodLog`, `PeriodSpan`, `CyclePrediction` marked `(new)`. |
| `domain/repository/` | 8 domain repository & storage interfaces | **VERIFIED** | All exist. `DailyEntryRepository`, `PeriodRepository` marked `(new)`. |
| `domain/usecase/` | 22 existing UseCases | **VERIFIED** | All exist and conform to `operator fun invoke()`. New UseCases marked `(new)`. |
| `presentation/ui/auth/` | `PasscodeAuthFragment.kt`, `ProfileSetupFragment.kt` | **VERIFIED** | Both exist. |
| `presentation/ui/calendar/` | Does not exist yet | **VERIFIED** | Correctly marked as `(new)`. |
| `presentation/ui/dashboard/` | `DashboardFragment.kt` + adapters & state models | **VERIFIED** | Exists. |
| `presentation/ui/recipe/` | `RecipeListFragment.kt`, `RecipeBuilderFragment.kt` + dialogs/adapters | **VERIFIED** | Exists. |
| `presentation/ui/search/` | `FoodSearchBottomSheet.kt`, `CreateCustomFoodDialogFragment.kt` | **VERIFIED** | Exists. |
| `presentation/ui/settings/` | `SettingsFragment.kt` + state models | **VERIFIED** | Exists. |
| `presentation/viewmodel/` | 7 active ViewModels | **VERIFIED** | All exist. Legacy `MealViewModel.kt` sits at root of `presentation/` (see Finding 4). |
| `di/AppModule.kt` | `app/src/main/java/com/example/myfoodtracker/di/AppModule.kt` | **VERIFIED** | Centralized DI module exists. |

---

## 4. Deep Reality Check on Architectural Decisions

### Finding 1: Room Schema Baseline Gap for `Migration(4, 5)`
- **Severity:** HIGH
- **Spine Reference:** AD-9 ("`daily_entries` and `period_logs` MUST reside in the unified `AppDatabase` (`version = 5+`, `exportSchema = true`). `fallbackToDestructiveMigration()` is prohibited on `AppDatabase`; every schema increment MUST provide an explicit Room `Migration(old, new)`.")
- **Codebase Reality:**
  - `AppDatabase.kt` currently declares:
    ```kotlin
    @Database(
        entities = [
            MealEntryEntity::class,
            FoodEntity::class,
            UserProfileEntity::class,
            UserDailyGoalEntity::class,
            WaterLogEntity::class,
            RecipeEntity::class,
            RecipeIngredientEntity::class
        ],
        version = 4,
        exportSchema = false
    )
    ```
  - `app/schemas/com.example.myfoodtracker.data.db.AppDatabase/` does **not exist**. There is no `4.json` schema on disk.
  - Room's `MigrationTestHelper` requires `4.json` to instantiate version 4 and verify `Migration(4, 5)`.
  - In `AppModule.kt`, the database builder currently contains:
    ```kotlin
    Room.databaseBuilder(get(), AppDatabase::class.java, "meals_database")
        .fallbackToDestructiveMigration()
        .allowMainThreadQueries()
        .build()
    ```
  - `_bmad-output/project-context.md` also instructs: *"If database models change, increment the database version in AppDatabase.kt and use .fallbackToDestructiveMigration() in the database builder in AppModule.kt for local dev simplicity."*
- **Action Required:**
  1. AD-9 must explicitly note that it **supersedes** the `project-context.md` rule.
  2. The Epic author must create a prerequisite task to generate `4.json` by briefly compiling with `exportSchema = true` at `version = 4` before bumping to `version = 5` and writing `Migration(4, 5)`.

---

### Finding 2: `BackupDatabaseUseCase.kt` Constants Desynchronization
- **Severity:** HIGH
- **Spine Reference:** AD-9 (`DatabaseBackupManager.kt`), FR-12
- **Codebase Reality:**
  - `BackupDatabaseUseCase.kt` (lines 108–119) declares:
    ```kotlin
    const val EXPECTED_USER_VERSION = 4

    val REQUIRED_TABLES = listOf(
        "meals",
        "foods",
        "users",
        "user_daily_goals",
        "water_logs",
        "recipes",
        "recipe_ingredients"
    )
    ```
  - `DatabaseBackupManager.kt` imports and uses both constants for backup creation (`PRAGMA user_version`) and candidate validation.
  - Validation Check 5 in `BackupDatabaseUseCase`:
    ```kotlin
    if (facts.actualUserVersion != facts.expectedUserVersion) {
        return BackupValidation.Invalid(BackupErrorReason.SCHEMA_VERSION_MISMATCH)
    }
    ```
  - When `AppDatabase` is bumped to version 5, any backup produced on version 5 will fail restore validation unless `EXPECTED_USER_VERSION` is updated to 5.
  - Furthermore, AD-9 binds `data/db/AppDatabase.kt`, `di/AppModule.kt`, `data/backup/DatabaseBackupManager.kt`, but **omits** `domain/usecase/BackupDatabaseUseCase.kt` from its binding list.
- **Action Required:**
  - Add `domain/usecase/BackupDatabaseUseCase.kt` to the `Binds:` list of AD-9.
  - Explicitly document that `EXPECTED_USER_VERSION` and `REQUIRED_TABLES` (adding `daily_entries`, `period_logs`) must be incremented in lockstep with Room version 5.
  - Clarify the backward compatibility policy: if restoring a v4 backup into a v5 app, whether SQLite migrations apply during restore or if candidate files require exact version parity.

---

### Finding 3: Diagram DAO Wiring Visual Conflation
- **Severity:** LOW (Cosmetic / Architectural Precision)
- **Spine Reference:** Section "Design Paradigm" (Mermaid diagram, lines 50–55)
- **Codebase Reality:**
  - The diagram displays:
    ```mermaid
    NutDAO[MealDao / WaterLogDao / RecipeDao / FoodCatalogDao]
    NutDAO --> AppDB[(AppDatabase v5+ SQLite)]
    NutDAO -->|FTS5 BundledSQLiteDriver| CatDB[(FoodCatalogDatabase SQLite)]
    ```
  - In reality:
    - `FoodCatalogDao` accesses **only** `FoodCatalogDatabase` (and requires `BundledSQLiteDriver`). It never touches `AppDatabase`.
    - `MealDao`, `WaterLogDao`, and `RecipeDao` access **only** `AppDatabase` (and use framework SQLite). They never touch `FoodCatalogDatabase`.
  - While AD-8 and AD-9 explain this decoupling in text, the diagram visually implies that all four DAOs connect to both databases.
- **Action Required:**
  - In the Mermaid diagram, decouple `FoodCatalogDao` into its own node pointing to `CatDB`, and point `MealDao / WaterLogDao / RecipeDao` exclusively to `AppDB`.

---

### Finding 4: Package Location of Legacy `MealViewModel`
- **Severity:** INFORMATIONAL
- **Spine Reference:** Section "Structural Seed" (`presentation/viewmodel/`)
- **Codebase Reality:**
  - In the repository, `MealViewModel.kt` sits directly in `presentation/MealViewModel.kt` (not in `presentation/viewmodel/`).
  - All modern ViewModels (`DashboardViewModel`, `FoodSearchViewModel`, `PasscodeAuthViewModel`, `ProfileSetupViewModel`, `RecipeBuilderViewModel`, `RecipeViewModel`, `SettingsViewModel`) live in `presentation/viewmodel/`.
  - `MealViewModel` is a known legacy M1 class preserved per Story 8.1 / deferred work D-1.
- **Action Required:**
  - No code changes needed; note in the seed or epic breakdown that legacy `MealViewModel` remains at `presentation/` until cleanly deprecated or removed in a future cleanup story.

---

### Finding 5: Exception to AD-6 Centralized DI in `MainApplication.kt`
- **Severity:** INFORMATIONAL
- **Spine Reference:** AD-6 ("All Koin DI declarations MUST reside centrally in `AppModule.kt`")
- **Codebase Reality:**
  - In `MainApplication.kt`:
    ```kotlin
    val restoreApplier = PendingRestoreApplier(this)
    val restoredCustomFoods = applyPendingRestore(restoreApplier)
    ```
  - This runs **before** `startKoin` because `meals_database` must be swapped before Room opens it.
  - `MainApplication.kt` explicitly documents this as an `AD-6 exception`.
- **Action Required:**
  - Acknowledge this legitimate cold-start lifecycle exception in AD-6 for documentation completeness.

---

## 5. Summary of Findings & Next Steps

| ID | Item | Severity | Component | Resolution Path |
| :--- | :--- | :--- | :--- | :--- |
| **V-1** | Missing Room Schema 4 JSON for `Migration(4, 5)` | **HIGH** | `AppDatabase.kt`, `app/schemas` | Compile v4 with `exportSchema = true` to capture `4.json` before bumping to v5. |
| **V-2** | `BackupDatabaseUseCase.kt` constants desynchronization | **HIGH** | `BackupDatabaseUseCase.kt` | Bind `BackupDatabaseUseCase.kt` in AD-9; bump `EXPECTED_USER_VERSION = 5` and update `REQUIRED_TABLES`. |
| **V-3** | Conflated DAO-to-DB connections in Mermaid diagram | **LOW** | Mermaid diagram in Spine | Separate `FoodCatalogDao` (`CatDB`) from Nutrition DAOs (`AppDB`). |
| **V-4** | Legacy `MealViewModel` path | **INFO** | `presentation/` | Document legacy placement in `presentation/MealViewModel.kt`. |
| **V-5** | `PendingRestoreApplier` DI exception | **INFO** | AD-6 / `MainApplication.kt` | Note pre-Koin lifecycle exception in AD-6. |

The Architecture Spine is verified accurate against the real codebase and is **approved for downstream epic decomposition** subject to addressing the schema baseline and backup version constants in Epic/Story definitions.
