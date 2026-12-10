---
type: prd
title: MyNotes PRD
status: final
created: 2026-10-31
updated: 2026-11-13
---

# PRD: MyNotes

## 0. Document Purpose
This Product Requirements Document (PRD) defines the functional requirements, user experience guidelines, and behavioral boundaries for **MyNotes** (formerly MyFoodTracker). It establishes the transition of the application into a personal, distraction-free journaling companion centered on well-being, body rhythm, and health condition notes, supported by an unobtrusive period tracking engine. The existing food, macro, recipe, and water tracking functionality is preserved intact as a secondary, standalone module. 

Technical architecture, data models, Room database schema extensions, and detailed import file specifications are decoupled from this document and maintained in [addendum.md](addendum.md).

---

## 1. Vision
**MyNotes** is a distraction-free, ad-free personal notes application designed for mindful journaling of health, daily rhythm, well-being, and nutrition.

Modern tracking and journaling applications are overwhelmed by intrusive advertisements, aggressive subscription paywalls, dubious algorithmic health advice, and predatory data broker harvesting of sensitive reproductive and wellness records. MyNotes restores digital sovereignty and cognitive calm:
1. **Calm Clarity**: A clean, soft-palette monthly calendar that communicates state at a glance through elegant horizontal spans and discrete status dots, avoiding visual clutter.
2. **Low-Profile Rhythm Tracking**: Reliable period tracking and next-cycle projection without pseudo-scientific fertility windows, gimmicky animations, or unwanted medical preaching.
3. **Dual-Domain Harmony**: Well-being notes and menstrual rhythm form the primary daily landing view, while comprehensive nutrition and macro tracking remain instantly accessible on a secondary tab with zero feature regression.
4. **Data Safety**: Offline-first storage with complete local backup, export, and historical import capabilities ensuring personal records are permanent and protected.

---

## 2. Target User

### 2.1 Jobs To Be Done
- **Contextual & Reflective**: Quickly record daily well-being, emotional state, physical symptoms, and freeform journal reflections in a unified sheet in under 15 seconds.
- **Rhythm Awareness**: Track menstrual cycles effortlessly with a single tap, observing past durations as continuous bars and anticipating upcoming cycles through simple mathematical projections.
- **Nutritional Maintenance**: Access granular macronutrient, meal, recipe, and water tracking when desired without having food tracking dictate the core identity of the app.
- **Data Preservation & Portability**: Import years of past cycle and note history from legacy apps or flat files and export complete backups on demand without cloud dependence.

### 2.2 Non-Users (v1)
- **Fertility & Conception Seekers**: Users requiring clinical basal body temperature charting, fertile window countdowns, or conception probability algorithms.
- **Task & Project Managers**: Users looking for to-do list managers, GTD task organizers, or deadline-based reminder tools.
- **Social / Community Sharers**: Users seeking community feeds, social accountability partner boards, or cloud sync across external friend circles.

### 2.3 Key User Journeys

- **UJ-1: Elena logs a quick morning well-being check-in**
  - **Persona & Context**: Elena, managing a busy schedule and seeking mindful health awareness, opens the app upon waking to record sleep quality and current physical/emotional state.
  - **Entry State**: Authenticated, lands directly on the Calendar (Month View).
  - **Path**: Taps today's date cell -> Unified Daily Entry Sheet slides up -> Taps "Rested" sleep chip, "Good" mood chip, and enters a brief sentence in the freeform note -> Taps Save / dismisses.
  - **Climax**: Today's cell immediately updates with a green status dot beneath the date number.
  - **Resolution**: Elena feels centered with zero friction; dismisses the app in under 10 seconds.

- **UJ-2: Elena records period onset and flow intensity**
  - **Persona & Context**: Elena experiences the start of her monthly period and logs the event discreetly.
  - **Entry State**: Calendar Month View.
  - **Path**: Taps the current date -> Toggles the top switch *"Period active today"* (defaults to Medium flow) -> Taps the "Cramps" symptom chip -> Taps Save.
  - **Climax**: Today's date cell displays a solid crimson horizontal pill bar segment and an amber symptom dot.
  - **Resolution**: Subsequent daily ongoing entries continue the solid bar until marked ended; future predicted cycle indicators adjust dynamically.

- **UJ-3: Elena inspects projected cycle timing for upcoming travel**
  - **Persona & Context**: Elena is planning a weekend trip 3 weeks in advance and wants to verify expected cycle dates.
  - **Entry State**: Calendar Month View.
  - **Path**: Views the current and subsequent month -> Observes the distinct dashed / 30% pastel pill bar projected across future dates based on her rolling cycle average.
  - **Climax**: Elena immediately identifies the predicted start and end dates with clear visual distinction from confirmed past logs.
  - **Resolution**: Elena completes her trip planning without encountering ads, notifications, or fertility pop-ups.

- **UJ-4: Elena navigates to log lunch in the nutrition module**
  - **Persona & Context**: Elena finishes lunch and logs a meal and water intake.
  - **Entry State**: App Home (Calendar View).
  - **Path**: Taps "Nutrition" on the bottom navigation bar -> Lands on the familiar Nutrition Dashboard -> Quick-adds calories/macros or searches the local food database -> Logs 250ml water -> Switches back to Calendar or exits.
  - **Climax**: Nutrition logging executes with identical speed and UI as before, completely unaffected by the calendar/notes domain.
  - **Resolution**: Both domains maintain crisp boundary isolation.

- **UJ-5: Elena migrates multi-year historical cycle data**
  - **Persona & Context**: Elena transitions from a cluttered third-party tracker, migrating 3 years of cycle dates and notes.
  - **Entry State**: Settings & Data Tab.
  - **Path**: Selects "Import Historical Data" -> Chooses a local CSV / flat JSON file containing dates, record types, and notes -> Reviews validation preview ("Found 38 cycles, 142 notes across 2023–2026") -> Confirms import.
  - **Climax**: Calendar updates instantly with past solid cycle bars and note dots; rolling average calculator initializes using mature historical data.
  - **Resolution**: Elena has complete historical continuity without manual re-entry.

---

## 3. Glossary

- **Calendar Grid**: The default monthly view displaying date cells, active/predicted period pill bars, and categorized status dots.
- **Daily Entry Sheet**: The unified bottom sheet or modal container for a single date containing structured check-in chips, period flow controls, and freeform text.
- **Period Span**: A continuous sequence of days logged as active menstruation, defined by a start date, end date, and flow records.
- **Past Confirmed Period**: A recorded period span rendered as a solid, high-contrast pill bar (deep rose / crimson).
- **Future Predicted Cycle**: An algorithmic projection of the next cycle start and duration, rendered as a distinct dashed, striped, or 30% opacity pastel bar.
- **Category Status Dot**: A compact circular indicator placed under the date number (maximum 3 per cell) representing logged notes:
  - *Green*: Wellness, energy, sleep, or activity.
  - *Purple/Blue*: Mood or emotional check-in.
  - *Amber/Orange*: Physical symptoms (e.g., cramps, headache, bloating).
- **Check-in Chip**: A single-tap selectable attribute (e.g., "Pleasant", "Cramps", "Fatigued") providing structured, fast categorization.
- **Freeform Journal Note**: An unconstrained text canvas within the Daily Entry Sheet for personal writing.
- **Rolling Average Window**: The dynamic calculation window evaluating the user's last 3 to 6 completed cycles to estimate cycle length.
- **Anomaly Cycle**: A cycle whose length exceeds statistical thresholds (<18 or >60 days), filtered from rolling average calculations unless manually verified.
- **Nutrition Module**: The secondary top-level section housing the existing Food Tracker (macros, meals, recipes, food catalog, water tracking).

---

## 4. Features

### 4.1 Feature 1: Month Calendar View & Visual Indicators
**Description:** Serves as the primary landing surface of MyNotes. Displays a clean, uncluttered 1-month grid with month-to-month pagination. Multi-day period spans render as continuous horizontal pill bars across day cells. Daily notes and check-ins display as categorized status dots directly below the date number. Realizes UJ-1, UJ-2, UJ-3.

#### FR-1: Default Month Calendar Display
The system must render a standard 7-column (Monday or Sunday start per locale) monthly calendar grid upon application startup.
- **Consequences (testable):**
  - Opening the app after authentication displays the current calendar month with today highlighted.
  - User can swipe horizontally or tap previous/next chevron buttons to paginate between months.

#### FR-2: Continuous Multi-Day Period Pill Bars
The system must render period spans across the calendar grid as continuous horizontal pill bars with rounded outer endpoints.
- **Consequences (testable):**
  - Confirmed past period spans render with a solid fill in primary accent crimson.
  - A multi-day period spanning across a week boundary breaks cleanly at the weekend edge and continues on the next row.
  - Projected future period spans render with a visually distinct pattern (dashed border or 30% opacity pastel fill).

#### FR-3: Category Status Dots
The system must render up to 3 compact category status dots beneath the day numeral when notes or check-ins exist for that date.
- **Consequences (testable):**
  - Displays a green dot if energy, sleep, or general wellness chips are selected.
  - Displays a purple/blue dot if emotional mood chips are selected.
  - Displays an amber/orange dot if physical symptom chips are selected.
  - Displays a neutral indicator dot if only freeform text is present without chips.
  - Caps visible dots at 3 per day to prevent visual overflow.

---

### 4.2 Feature 2: Unified Daily Entry & Journaling Sheet
**Description:** A modal entry sheet triggered by tapping any day on the calendar grid. Combines rapid-tap structured metadata with an expandable freeform journal card. Realizes UJ-1, UJ-2.

#### FR-4: Daily Sheet Invocation & Persistence
The system must open the Unified Daily Entry Sheet upon tapping any date cell in the calendar grid and persist all changes locally upon dismissal or save.
- **Consequences (testable):**
  - Tapping a date opens the sheet populated with existing records for that date.
  - Sheet header clearly displays the formatted target date (e.g., "Tuesday, Nov 3, 2026").
  - Dismissing or tapping "Done/Save" commits changes to Room DB within 100ms.

#### FR-5: Instant Period Toggle & Flow Intensity Selector
The system must provide an instant period active toggle with a 4-state flow intensity selector at the top of the Daily Entry Sheet.
- **Consequences (testable):**
  - Toggling "Period Active" enables the flow selector defaulting to "Medium".
  - Flow states available: Spotting, Light, Medium, Heavy.
  - Toggling off removes the period active status for that day.

#### FR-6: Structured Quick Check-in Chips
The system must provide categorized, selectable chip sets for rapid daily self-assessment.
- **Consequences (testable):**
  - Mood selector: Pleasant, Neutral, Unpleasant.
  - Energy & Sleep chips: Well-rested, Tired, High energy, Low energy.
  - Physical symptom chips: Cramps, Headache, Bloating, Backache, Tender breasts.
  - Tapping a chip toggles its active state; multiple symptoms can be selected simultaneously.

#### FR-7: Freeform Journal Text Area
The system must provide an expandable, distraction-free text editor within the Daily Entry Sheet for unstructured thoughts.
- **Consequences (testable):**
  - Text area supports multi-line input without character limits.
  - Auto-saves content without requiring separate submission.

---

### 4.3 Feature 3: Period Prediction & Cycle Engine
**Description:** An on-device calculation engine that calculates historical cycle statistics and projects the next likely period onset date and duration without external API calls. Realizes UJ-2, UJ-3.

#### FR-8: Cold-Start Baseline Configuration
The system must provide a user-configurable baseline cycle length and period duration for cold-start prediction before sufficient historical data is recorded.
- **Consequences (testable):**
  - Default baseline cycle length is 28 days; default bleeding duration is 5 days.
  - User can edit baseline values in Settings.
  - System projects future period dates using the baseline when fewer than 3 historical cycles are logged.

#### FR-9: Rolling Average Adaptive Prediction
The system must compute projected cycle start dates using a rolling average of the user's last 3 to 6 completed cycles once sufficient history exists.
- **Consequences (testable):**
  - When ≥3 completed cycles exist, the predicted start date equals `(Last Period Start Date) + (Mean Cycle Length of last N cycles, where 3 ≤ N ≤ 6)`.
  - Predicted duration equals the average bleeding length of the last N cycles rounded to nearest integer days.

#### FR-10: Anomaly Filtering
The system must exclude abnormal cycle durations from the rolling average calculation to prevent skewed projections.
- **Consequences (testable):**
  - Any historical cycle interval shorter than 18 days or longer than 60 days is tagged as an anomaly.
  - Anomaly cycles are excluded from the rolling average calculation unless the user explicitly toggles "Include in predictions".

---

### 4.4 Feature 4: Historical Data Import & Backup Management
**Description:** Utilities to import multi-year cycle and journal records from legacy apps or flat formats, and to perform full local database backups. Realizes UJ-5.

#### FR-11: Flat Format Historical Data Import
The system must parse and import structured historical records from a local file (CSV / JSON format).
- **Consequences (testable):**
  - Accepts rows with schema: `date` (ISO-8601), `record_type` (`period_start`, `period_ongoing`, `period_end`, or `note`), optional `intensity`, and optional `note` text.
  - Reconstructs contiguous period spans and individual daily notes atomically.
  - Displays a summary dialog indicating total imported cycles and notes prior to confirmation.

#### FR-12: Full Offline Backup and Export
The system must export and restore the unified database (encompassing notes, cycles, and food tracking) to user-selected local storage.
- **Consequences (testable):**
  - Creates a timestamped local backup archive.
  - Restoring an archive replaces local records cleanly without orphaned relationships.

---

### 4.5 Feature 5: Secondary Domain Navigation & Food Tracker Isolation
**Description:** Preserves the complete existing food, macro, recipe, and water tracking functionality on a dedicated top-level navigation tab, completely decoupled from the notes/calendar experience. Realizes UJ-4.

#### FR-13: Top-Level Navigation Architecture
The system must provide a permanent bottom navigation bar with 3 primary destinations:
1. **Calendar / Notes** (Default landing view)
2. **Nutrition** (Existing Food Tracker module)
3. **Settings & Data** (Configuration, backups, and import utilities)
- **Consequences (testable):**
  - Switching between tabs preserves the scroll and state of each destination.
  - Cold launch or login navigation lands on the Calendar / Notes tab.

#### FR-14: Nutrition Module Isolation
The system must preserve existing food, macro, recipe, and water tracking views, ViewModels, and database tables without modification to their business logic or UI layout.
- **Consequences (testable):**
  - Logging food items, searching FTS5 food database, adding recipes, and tracking water function identically to previous builds.
  - No database migration alters or corrupts existing food tracking entities (`MealEntity`, `FoodItemEntity`, `WaterLogEntity`).

---

## 5. Explicit Non-Goals

1. **No Fertile Window or Conception Gimmicks**: The app will not calculate "fertile windows", display "ovulation flowers", or provide conception probabilities.
2. **No Unsolicited Health Advice**: The app will not display automated lifestyle advice, articles, or speculative tips regarding women's health.
3. **No Commercial Trackers or Analytics**: No third-party analytics SDKs, advertising networks, or telemetry trackers will ever be incorporated.
4. **No Mandatory Cloud Sync**: The core user experience will not require account registration or cloud server connections.
5. **No Disruptive Overhaul of Food Tracking**: Existing nutrition tracking flows will not be redesigned or combined into the calendar view; they remain cleanly partitioned.

---

## 6. MVP Scope

### 6.1 In Scope
- Bottom navigation bar introducing Calendar (Notes), Nutrition (Existing), and Settings destinations.
- 1-month Calendar View with continuous past period pill bars, future predicted cycle bars, and up to 3 colored category status dots.
- Unified Daily Entry Sheet with period active toggle, 4 flow intensity states, quick check-in chips (mood, energy, sleep, symptoms), and freeform note text.
- Adaptive cycle prediction engine (configurable baseline + 3–6 cycle rolling average + anomaly filtering).
- Flat file historical data import (CSV/JSON) for periods and notes.
- Soft-palette visual theme (warm undertones and gentle greens, avoiding jarring primary color mixes).

### 6.2 Out of Scope for MVP
- Direct reverse-engineering of proprietary binary backup formats from third-party apps (deferred to post-MVP; the fallback flat format covers MVP migration).
- Automated cloud backups (e.g. Nextcloud/WebDAV/Google Drive private storage) — deferred to v2.
- Calendar view zooming (Week view or Year heatmaps) — deferred to v2.
- Rich-text / markdown formatting inside freeform notes — plain text for MVP.

---

## 7. Cross-Cutting NFRs & Guardrails

- **NFR-1: Data Privacy & Local Sovereignty**: All journal entries, period records, and health notes must be stored strictly within the local Room database. No network requests may transmit user health or journal data.
- **NFR-2: Performance & Frame Rate**: The Month Calendar View must render date cells, pill bars, and status dots smoothly at 60fps; date cell tap-to-sheet latency must not exceed 100ms.
- **NFR-3: Aesthetic & Ergonomic Simplicity**: Visual styling must adhere to soft, warm tones with muted greens and understated rose accents. High-contrast neon colors and dense visual decoration are forbidden.
- **NFR-4: Database Integrity**: Schema migrations from the existing Room database version to accommodate `DailyEntry` and `PeriodSpan` entities must execute non-destructively for existing food and profile records.

---

## 8. Success Metrics & Counter-Metrics

### Primary Metrics
- **SM-1: Daily Journaling Speed**: A user can log their daily well-being check-in or period status in under 15 seconds. Validates FR-4, FR-5, FR-6.
- **SM-2: Prediction Reliability**: For regular cycles, the predicted cycle onset falls within ±2 days of actual onset after 3 recorded cycles. Validates FR-8, FR-9, FR-10.
- **SM-3: Migration Success**: 100% of valid historical rows in the flat import format are parsed into correct date cells without data loss. Validates FR-11.

### Counter-Metrics (Do Not Optimize)
- **SM-C1: Time Spent in App**: Do **not** optimize for user session duration. A shorter session indicates successful, friction-free logging.
- **SM-C2: Streak Gamification**: Do **not** introduce artificial streak badges, push notification nudges, or guilt mechanics for missed days.

---

## 9. Open Questions & Assumptions Index

### Open Questions (Triage Status)
1. **OQ-1: Multi-line text in CSV vs. JSON**: *Resolved in addendum §3.* Both RFC 4180 escaped CSV and structured JSON arrays are supported by the import specification.
2. **OQ-2: Optional Passcode Lock on Launch**: *Resolved (updated 2026-12-09).* Replaced custom 4-digit PIN/PBKDF2 with Settings-configurable AndroidX `BiometricPrompt` (`BIOMETRIC_WEAK | DEVICE_CREDENTIAL`), requiring OS credential enrollment to turn ON and immediate `BiometricPrompt` confirmation on `ON -> OFF`.

### Assumptions Index
- `[ASSUMPTION: Default Cycle Baseline]`: 28-day cycle length and 5-day period duration serve as standard starting baselines before 3 cycles are recorded. (Ref: §4.3, FR-8)
- `[ASSUMPTION: Anomaly Boundaries]`: Menstrual cycles < 18 days or > 60 days represent outliers that should not distort rolling average predictions without user verification. (Ref: §4.3, FR-10)
- `[ASSUMPTION: Status Dot Max Limit]`: A maximum of 3 colored dots per calendar day cell prevents visual clutter while conveying multidimensional state. (Ref: §4.1, FR-3)
- `[ASSUMPTION: Navigation Preference]`: A persistent 3-item bottom navigation bar provides the most natural separation between Journaling and Nutrition. (Ref: §4.5, FR-13)
