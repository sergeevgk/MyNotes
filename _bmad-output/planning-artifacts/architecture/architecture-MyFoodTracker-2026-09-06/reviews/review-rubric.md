# Architecture Spine Review: Rubric Walker Gate

**Target:** `ARCHITECTURE-SPINE.md` (MyNotes / MyFoodTracker)  
**PRD Reference:** `prd-MyFoodTracker-2026-10-31/prd.md` + `addendum.md`  
**Reviewer:** Rubric Walker (Architecture Spine Reviewer Gate)  
**Date:** 2026-11-13  
**Verdict:** **PASS WITH ADVISORIES** (Acceptable for Epic Breakdown with 2 Medium and 3 Low Advisories)

---

## 1. Executive Summary & Verdict

The Architecture Spine for **MyNotes (MyFoodTracker)** serves as an exemplary build substrate. It establishes a crisp, lean set of invariants (AD-1 through AD-13) that effectively constrain downstream implementation units (epics and stories) while avoiding premature over-specification. It strictly honors the brownfield architecture (Clean Architecture + MVVM, synchronous Room database access, centralized Koin DI, SQLite FTS5 catalog search via `BundledSQLiteDriver`, and offline database backup management), while decisively governing the introduction of the new MyNotes domain (Calendar, Daily Sheet, Period Logs, and Cycle Engine).

Every functional requirement (FR-1 through FR-14) and non-functional requirement (NFR-1 through NFR-4) from the PRD is mapped to concrete structural components and architectural decisions.

A few minor architectural ambiguities exist around:
1. Concurrency boundaries for batch historical file import (reconciling FR-11 with AD-2's synchronous main-thread rule),
2. Serialization format for the `symptoms` collection in Room (`DailyEntryEntity`),
3. Status dot category prioritization in presentation logic,
4. SharedPreferences contract naming for cycle settings and anomaly overrides,
5. Updating `BackupDatabaseUseCase` constants in lockstep with the Room v5 schema bump.

These findings do not block epic decomposition, but addressing them will eliminate lingering divergence risks during story execution.

---

## 2. Good-Spine Checklist Audit

### 2.1 Does it fix the real divergence points for the level below and miss none?
**Rating: PASS (with minor advisories)**

The level below consists of development epics and user stories for:
- Navigation & shell redesign (3-tab BottomNav + auth gate),
- Calendar month grid and visual pill-bar/dot indicators,
- Daily entry bottom sheet with rapid check-in chips and notes,
- Cycle prediction engine and anomaly detection,
- Historical flat file import and unified database backup/restore.

The spine decisively resolves the critical divergence points:
- **Layering & Dependencies:** AD-1, AD-3, AD-4, AD-5, AD-6 prevent UI-to-DB leaks, circular dependencies, and scattered DI.
- **Domain Decoupling:** AD-10 prevents contaminating existing Nutrition models/DAOs with Notes abstractions.
- **Database Partitioning & Evolution:** AD-9 locks down that `daily_entries` and `period_logs` reside inside the unified `AppDatabase` (bumping to v5 with explicit migrations), rather than spinning off a separate database or using destructive fallbacks.
- **Calculation Single Source of Truth:** AD-11 prevents divergent cycle calculation logic between Calendar, Daily Sheet, and Settings by enforcing a single domain UseCase.
- **Import Merge Semantics:** AD-12 defines exact date-level conflict resolution (append notes, union symptoms, keep existing period logs) inside an atomic transaction.
- **Navigation Shell Invariants:** AD-13 secures the authentication lock gate and tab visibility rules.

**Misses / Gaps Identified:**
- *Import Threading:* AD-2 forbids coroutines for Room DAO access, but large batch file imports (FR-11) can cause ANRs if executed on the Android main thread. (See Finding 1).
- *Symptoms TypeConverter:* AD-9 does not specify the SQLite column serialization format for `List<String>` symptoms. (See Finding 2).

---

### 2.2 Is every AD's Rule enforceable and does it actually prevent its stated divergence?
**Rating: PASS**

Each of the 13 Architectural Decisions (ADs) specifies a clear scope (`Binds`), an explicit failure mode (`Prevents`), and an actionable, testable constraint (`Rule`):
- **AD-1 (Layer Boundaries):** Enforceable via package import inspection and lint checks.
- **AD-2 (Synchronous Room Access):** Enforceable by prohibiting `suspend` on Room DAO methods and verifying `.allowMainThreadQueries()`.
- **AD-3 (Model Decoupling):** Enforceable by asserting no Room annotations appear in `domain/model/`.
- **AD-4 (UseCase Factory Pattern):** Enforceable by checking `operator fun invoke()` and Koin `factory` registration.
- **AD-5 (View Binding Lifecycle):** Enforceable by checking `_binding = null` in `onDestroyView()` and `viewLifecycleOwner` in Fragment observers.
- **AD-6 (Centralized Koin Registration):** Enforceable by verifying all DI bindings exist in `AppModule.kt`.
- **AD-7 (Cascade Deletes):** Enforceable via Room entity `@ForeignKey` annotations and index declarations.
- **AD-8 (FTS5 Search Engine):** Enforceable via `BundledSQLiteDriver` and Room FTS5 trigger verification.
- **AD-9 (Unified AppDatabase & Migrations):** Enforceable by asserting `fallbackToDestructiveMigration()` is absent and `Migration(4, 5)` exists.
- **AD-10 (Dual-Domain Isolation):** Enforceable by checking that existing Nutrition DAOs/entities are untouched.
- **AD-11 (Single Cycle Prediction UseCase):** Enforceable by code review ensuring ViewModels delegate to the single domain UseCase.
- **AD-12 (Atomic Import & Merge):** Enforceable via unit/integration tests verifying atomic rollback and date-level merge rules.
- **AD-13 (Auth Gate & BottomNav):** Enforceable via navigation graph inspection and UI destination listener tests.

Every rule directly prevents its stated divergence mode.

---

### 2.3 Could anything under Deferred let two units diverge?
**Rating: PASS (with minor advisory)**

The `Deferred` section contains 5 items:
1. **DB-Backed Cycle Settings & Anomaly Override Table:** Deferring Room storage in favor of `SharedPreferences` is a sound scope reduction for v1. However, because anomaly overrides (per-cycle inclusion/exclusion flags) have non-trivial state, omitting a named abstraction or key format could lead Story 4.x and Story 3.x to diverge on preference keys. (See Finding 4).
2. **Third-Party Binary Backup Reverse-Engineering:** Pure omission; fallback flat format is fully specified. Cannot diverge.
3. **Self-Hosted / Automated Cloud Backup:** Pure omission; no code built for this in v1. Cannot diverge.
4. **Calendar Zooming & Rich-Text Notes:** Clear boundary; plain text is explicitly enforced in FR-7. Cannot diverge.
5. **Camera OCR / On-Device AI & Health Connect Sync:** Pure omission. Cannot diverge.

---

### 2.4 Does it ratify rather than contradict the brownfield codebase?
**Rating: PASS**

The spine directly ratifies the brownfield conventions:
- **Room 3 & Drivers:** It ratifies `Room 3.0.3` with `allowMainThreadQueries()`, keeping framework SQLite for `AppDatabase` and `BundledSQLiteDriver` exclusively for `FoodCatalogDatabase` (AD-8).
- **Migration Strategy:** The brownfield `AppDatabase` is at version 4. While `project-context.md` previously allowed `fallbackToDestructiveMigration()` during early feature spikes, AD-9 correctly ratifies production-grade data safety: bumping to version 5 with an explicit `Migration(4, 5)` to protect user meal, profile, and water records during the transition to MyNotes.
- **Backup Subsystem:** AD-9 and the Capability Map ratify `DatabaseBackupManager.kt` and `BackupDatabaseUseCase.kt` as the atomic SQLite snapshot mechanism.
- **DI & Navigation:** Ratifies centralized Koin in `AppModule.kt` and Jetpack Navigation starting at `passcodeAuthFragment`.

---

### 2.5 Does it cover the MyNotes PRD capabilities (FR-1..FR-14, NFR-1..NFR-4)?
**Rating: PASS**

The Capability Map directly aligns all requirements:
- **FR-1..FR-3 (Calendar Grid, Pill Bars, Status Dots):** Mapped to `presentation/ui/calendar/`, `CalendarViewModel.kt`, governed by AD-1, AD-5, AD-11, AD-13.
- **FR-4..FR-7 (Daily Entry Sheet, Period Toggle, Chips, Freeform Note):** Mapped to `DailyEntryBottomSheet`, `DailyEntryDao`, `PeriodLogDao`, governed by AD-2, AD-3, AD-4, AD-9.
- **FR-8..FR-10 (Baseline, Rolling Average, Anomaly Filter):** Mapped to domain prediction UseCase and `data/local/`, governed by AD-1, AD-4, AD-11.
- **FR-11 (Flat Format Import):** Mapped to `data/export/`, `HistoricalImportParser`, governed by AD-2, AD-9, AD-12.
- **FR-12 (Unified Offline Backup/Restore):** Mapped to `DatabaseBackupManager.kt`, governed by AD-9.
- **FR-13..FR-14 (Bottom Nav, Auth Gate, Nutrition Isolation):** Mapped to `MainActivity.kt`, `nav_graph.xml`, `DashboardFragment`, governed by AD-10, AD-13.
- **NFR-1 (Privacy & Offline Sovereignty):** Fully satisfied by Operational Envelope (zero network permissions, 100% on-device).
- **NFR-2 (Performance & Frame Rate):** Supported by synchronous local Room access (AD-2) and FTS5 prefix indexing (AD-8).
- **NFR-3 (Aesthetic & Ergonomic Simplicity):** Reflected in Consistency Conventions and UI structure.
- **NFR-4 (Database Integrity):** Enforced by AD-9 (prohibition of destructive migrations on `AppDatabase`).

---

### 2.6 Is every dimension the altitude owns decided, deferred, or an open question?
**Rating: PASS**

The spine addresses all dimensions appropriate to feature altitude:
- **Design Paradigm:** Decided (Clean Architecture + MVVM).
- **Persistence Architecture:** Decided (Unified Room `AppDatabase` v5+ and separate `FoodCatalogDatabase`).
- **State Flow & Presentation:** Decided (LiveData with `viewLifecycleOwner`, ViewModels expose `LiveData<ViewState>`).
- **Dependency Management:** Decided (Centralized Koin in `AppModule.kt`).
- **Domain Algorithms:** Decided (Contiguity gap `<= 1` day, anomaly bounds `< 18` or `> 60` days, rolling average of last 3–6 cycles).
- **Operational & Environmental Envelope:** Decided (Min SDK 35, Target SDK 36, 100% offline APK, local SQLite residency, user-driven local backup).
- **Consistency Conventions:** Decided (Naming, data formats, sealed state error handling, testing boundaries without emulators).
- **Out of Scope / Future:** Explicitly deferred (Room cycle settings, binary imports, cloud sync, rich text).

---

## 3. Detailed Findings & Recommendations

### Finding 1: Historical Import Threading & ANR Risk under AD-2
- **Severity:** **MEDIUM**
- **Impact Area:** FR-11, AD-2, AD-12
- **Description:** AD-2 prohibits coroutines and `suspend` functions for local Room DAO access, requiring `.allowMainThreadQueries()`. However, FR-11 specifies parsing and merging multi-year historical files (potentially containing hundreds of rows, dates, and notes). Running disk I/O, parsing, validation, and an atomic Room `@Transaction` with batch inserts on the Android main thread risks UI freezes or ANR dialogs.
- **Recommendation:** Clarify in AD-2 or AD-12 that while Room DAO methods remain synchronous blocking calls, batch import execution (`HistoricalImportUseCase` or its caller) MUST be dispatched on a background thread (e.g. `Dispatchers.IO`) to keep the UI thread responsive during long import operations.

---

### Finding 2: Missing Room `@TypeConverter` Format Invariant for `DailyEntryEntity.symptoms`
- **Severity:** **MEDIUM**
- **Impact Area:** FR-6, FR-11, AD-9, Data Layer
- **Description:** In `DailyEntryEntity`, the `symptoms` field is defined as `List<String>`. Room cannot store collections natively and requires a `@TypeConverter`. The addendum notes `// TypeConverter JSON/CSV`, and §3.1 uses semicolon-separated strings (`cramps;headache`). If the database converter uses JSON (e.g., `["cramps","headache"]`) while import/export parsers assume comma- or semicolon-separated values, or if two builders implement the Room converter differently, data corruption or divergence in merge logic (AD-12) could occur.
- **Recommendation:** Fix the invariant in AD-9 or Consistency Conventions: specify the canonical serialization format for `symptoms` in the SQLite database column (e.g., JSON array string vs comma-separated string).

---

### Finding 3: Status Dot Prioritization & Mapping Rule (FR-3)
- **Severity:** **LOW / ADVISORY**
- **Impact Area:** FR-3, AD-1, AD-5
- **Description:** FR-3 caps status dots at 3 per day cell across 4 categories: Green (wellness/sleep/energy), Purple/Blue (mood), Amber/Orange (physical symptoms), and Neutral (text-only note). If a user logs all 4 on a single day, the spine does not define the priority order for which 3 dots are rendered, nor does it specify whether the categorization logic belongs to a domain model property or presentation mapper.
- **Recommendation:** Document in Consistency Conventions that status dot mapping is a pure presentation concern and define the display priority order (e.g., Symptom > Mood > Wellness > Note).

---

### Finding 4: Storage Contract for Cycle Configuration (AD-11 & Deferred #1)
- **Severity:** **LOW / ADVISORY**
- **Impact Area:** FR-8, FR-10, AD-11, Deferred #1
- **Description:** AD-11 and Deferred #1 specify storing baseline cycle lengths and per-cycle anomaly overrides in `SharedPreferences`. However, unlike session and lockout preferences (which define `SharedPrefsSessionStorage` and `SharedPrefsPasscodeAttemptTracker`), the spine does not name a dedicated preferences store abstraction for cycle settings.
- **Recommendation:** Name `CyclePreferencesStore` (or `SharedPrefsCycleStorage`) in `data/local/` and register it in `AppModule.kt` under AD-6 and the Structural Seed.

---

### Finding 5: Synchronizing `BackupDatabaseUseCase` with Room Version 5 Bump
- **Severity:** **LOW / ADVISORY**
- **Impact Area:** FR-12, AD-9, `DatabaseBackupManager`
- **Description:** AD-9 binds `DatabaseBackupManager.kt` and mandates Room schema version 5+. In the brownfield codebase, `BackupDatabaseUseCase.kt` contains hardcoded validation constants (`EXPECTED_USER_VERSION = 4` and `REQUIRED_TABLES`). When bumping `AppDatabase` to version 5, these constants must be updated to avoid rejecting valid backups.
- **Recommendation:** Add `domain/usecase/BackupDatabaseUseCase.kt` to the `Binds` list of AD-9 alongside `AppDatabase.kt` and `DatabaseBackupManager.kt`.

---

## 4. Conclusion & Next Steps

The Architecture Spine is architecturally sound, thoroughly grounded in the existing codebase, and ready to serve as the foundation for epic and story decomposition. Addressing the 2 Medium and 3 Low advisories above during epic planning will ensure smooth and completely convergent story execution.
