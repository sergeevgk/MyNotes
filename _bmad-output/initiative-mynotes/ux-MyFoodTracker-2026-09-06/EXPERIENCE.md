---
name: MyNotes
status: final
sources:
  - _bmad-output/initiative-mynotes/prd-MyFoodTracker-2026-10-31/prd-MyFoodTracker-2026-10-31.md
  - _bmad-output/initiative-mynotes/prd-MyFoodTracker-2026-10-31/addendum.md
  - {planning_artifacts}/DESIGN_VISION_AND_REFERENCES.md
updated: 2026-11-13
---

# EXPERIENCE.md: MyNotes Experience & Information Architecture

## Foundation

**MyNotes** (formerly MyFoodTracker) is a single-device, offline-first Android application optimized for phones and tablet/foldable layouts. It follows Android Material Design 3 guidelines with View Binding / Jetpack Navigation and Compose UI parity. All health, cycle, journal, and nutrition records remain strictly on-device in the local Room database with zero telemetry or network transmission.

Visual identity tokens, colors, shapes, and typography are governed by [DESIGN.md](DESIGN.md) and cross-referenced below using `{colors.*}`, `{rounded.*}`, and `{spacing.*}` syntax. This document owns information architecture, component behavior, state treatments, interaction primitives, accessibility, and key user flows.

---

## Information Architecture

MyNotes uses a 3-tab **Bottom Navigation Bar** (`80dp`, `{colors.surface-raised}`) visible across the 3 top-level destinations (`Calendar / Notes`, `Nutrition`, `Settings & Data`) and **hidden** (along with top app bar actions) on the optional **Passcode Lock Screen**. No navigation drawer is used. Modal sheets stack at most one level deep.

| Surface | Reached From | Purpose | Key Components |
|---|---|---|---|
| **Passcode Lock Screen** *(Optional)* | Dynamic `startDestination` on cold start or warm-resume gate (only when Passcode Lock is ON) | Locally authenticate single-device local profile before revealing journal or nutrition data | 4-digit PIN Indicator Dots, Numeric Keypad, Error Label *(Bottom Navigation Bar & top bar hidden)* |
| **Calendar / Notes** *(Default Landing)* | Dynamic `startDestination` on launch (when Passcode Lock is OFF) / Bottom Nav Tab 1 | View 1-month grid with confirmed/predicted period pill bars and category status dots | Month Header (Chevrons + Swipe), 7-Column Month Calendar Grid, Continuous Period Pill Bars, Category Status Dots (max 3) |
| **Unified Daily Entry Sheet** | Tapping any date cell on Calendar / Notes | Log or edit period status/flow, quick check-in chips, and freeform journal text for a single day | Date Header, Period Active Switch + 4-State Flow Selector, Mood / Energy & Sleep / Symptom Chips, Freeform Journal Canvas, `Done` Action |
| **Nutrition** *(Preserved)* | Bottom Nav Tab 2 | Full food, macro, recipe, and water tracking isolated from journaling | Horizontal Week Navigation Strip, Macro Progress Header Card, Meal Slot Cards (`Breakfast`, `Lunch`, `Dinner`, `Snack`), Water Quick-Log Container Widget (`+250ml`), Nutrition FAB (`+`) |
| **Food Search & Autocomplete Sheet** *(Nutrition)* | Nutrition FAB (`+`) or Meal Slot Cards (`+`) | Search 50,000+ local FTS5 foods or custom library | Search Bar, Autocomplete List, `[+ Create Custom Food]` Button, Quick-Add Calories |
| **Log Food Quantity Modal** *(Nutrition)* | Selecting a food in Food Search & Autocomplete Sheet | Input weight/servings, choose meal slot, and log entry | Quantity Input/Slider, Unit Dropdown (`g`, `ml`, `servings`), Slot Picker, `Save` |
| **Custom Food Editor Screen** *(Nutrition)* | Food Search & Autocomplete Sheet (`+ Create Custom Food`) | Create custom food item with macro breakdown | Name/Brand Inputs, Macro Inputs (per 100g), Save to Library Toggle |
| **Settings & Data** | Bottom Nav Tab 3 | Configure cycle baseline, anomaly inclusion, optional passcode lock, historical import, DB backup/restore, and nutrition profile/CSV export | Passcode Lock Toggle, Cycle Baseline Inputs (`28d` / `5d`), Anomaly Inclusion List/Toggle, `Import Historical Data`, `Backup / Restore Database`, Nutrition Goals & CSV Export |
| **Historical Import Summary Dialog** | Settings & Data → `Import Historical Data` | Validate local CSV/JSON file and preview parsed cycles/notes before committing | File Summary (`Found X cycles, Y notes`), Conflict/Validation Status, `[Cancel]`, `[Confirm Import]` |

---

## Voice and Tone

Microcopy is calm, concise, non-judgmental, and respectful of user autonomy. Never preach, gamify, or offer unsolicited medical advice.

| Scenario | Recommended Microcopy | Anti-pattern / Avoid |
|---|---|---|
| **Empty Calendar / First Launch** | "Tap any day to add a note or log your cycle." | "Start your wellness streak today!" |
| **Daily Entry Auto-Save** | "Saved." (or silent commit on dismiss) | "Awesome! 3-day check-in streak!" |
| **Cold-Start Prediction** | "Projected using your 28-day baseline. Updates after 3 cycles." | "Warning: Fertility window approaching!" |
| **Anomaly Cycle Flagged** | "Cycle of 64 days excluded from average. Include in predictions?" | "Irregular cycle detected — consult a doctor!" |
| **Historical Import Preview** | "Found 38 cycles and 142 notes (2023–2026). Import to device?" | "Syncing your health profile to the cloud…" |
| **Import Validation Error** | "Import stopped: invalid date format on line 42." | "Something went wrong! Try again." |
| **Passcode Lock Error** | "Incorrect passcode." | "Access denied! Too many attempts." |
| **Nutrition Save Confirmation** | "Logged 150g Chicken Breast." | "Great choice! +50 health points!" |
| **Empty Meal Slot (Nutrition)** | "No foods logged for Breakfast yet." | "You haven't eaten breakfast! Log now!" |

---

## Component Patterns

Behavioral rules for every visual component defined in `DESIGN.md`:

### 1. Bottom Navigation Bar
- **Behavior**: Single tap switches immediately between `Calendar / Notes`, `Nutrition`, and `Settings & Data`. Preserves scroll position and active date selection per tab. Uses `{colors.period-predicted}` pill indicator and `{colors.period-confirmed}` active icon.

### 2. Month Calendar Grid
- **Behavior**: Displays a single month in a 7-column grid (Monday or Sunday start per device locale). Swipe horizontally or tap header chevrons to paginate months. Tapping any date cell opens the **Unified Daily Entry Sheet** for that date in `< 100ms`.
- **MVP Scope**: Month View only. Week views and Year heatmaps are deferred post-MVP.

### 3. Continuous Period Pill Bar
- **Behavior**: Renders contiguous `PeriodLogEntity` spans (gap `<= 1` day) as continuous `{colors.period-confirmed}` bars (`{rounded.full}` outer endpoints) breaking cleanly across week rows. Projected spans from the rolling-average engine render in `{colors.period-predicted}` with a dashed `{colors.period-predicted-border}` stroke.

### 4. Category Status Dots
- **Behavior**: Computes presence per day from `DailyEntryEntity` and renders up to **3** `6dp` dots (`{rounded.full}`) beneath the period bar slot: `{colors.dot-wellness}` (sleep/energy), `{colors.dot-mood}` (mood), `{colors.dot-symptom}` (symptoms), or `{colors.dot-note}` (freeform text only).

### 5. Unified Daily Entry Sheet
- **Behavior**: Opens populated with existing `PeriodLogEntity` and `DailyEntryEntity` data for the selected date.
  - **Period Toggle & Flow**: Switching *"Period active today"* ON defaults flow to `Medium` and reveals `Spotting / Light / Medium / Heavy` (`{rounded.sm}`). Switching OFF clears period status for that day.
  - **Quick Check-in Chips**: Single-tap per-day toggleable chips (`{rounded.sm}`) for Mood (single-select valence), Energy & Sleep (`Well-rested` / `Tired` → `DailyEntryEntity.sleepQuality` `well_rested` / `poor`; `High energy` / `Low energy` → `DailyEntryEntity.energyLevel` `high` / `low`), and Physical Symptoms (multi-select). *(Timestamped micro check-ins throughout the day are deferred post-MVP.)*
  - **Freeform Journal Canvas**: Multi-line plain-text editor (`{colors.surface-subtle}`, `{rounded.md}`).
  - **Persistence**: Tapping `Done` or dismissing the sheet commits all changes atomically to Room DB in `< 100ms` and immediately updates the calendar cell's pill bar and dots.

### 6. Historical Import Summary Dialog
- **Behavior**: Parses user-selected local UTF-8 CSV or JSON file atomically before any database write. Validates ISO-8601 dates and `record_type` values; if valid, displays cycle/note totals and date range in `{rounded.lg}` dialog prior to `[Confirm Import]`.

### 7. Preserved Nutrition Components `[Nutrition Tab]`
- **Macro Progress Header Card**: Reactively updates calorie and macro totals (`< 50ms`) on every food log, edit, or swipe-delete; hides Protein/Carb/Fat gauges when macro targets are skipped, displaying only the Calorie gauge.
- **Horizontal Week Navigation Strip**: 7-day scrolling pill strip (`{rounded.xl}`, `{colors.accent-primary}` selected); swipe left/right shifts the week window.
- **Food Search & Autocomplete Sheet**: Keystroke triggers FTS5 prefix search (`< 50ms`), ranking frequent custom foods first; zero results surfaces `[+ Create Custom Food]`.
- **Water Quick-Log Container Widget**: Tapping `+250ml` (`{colors.water-primary}`) increments daily water total immediately with wave fill animation.
- **Preserved Sub-Surfaces (`Meal Slot Cards`, `Nutrition FAB (+)`, `Log Food Quantity Modal`, `Custom Food Editor Screen`)**: Inherit existing MyFoodTracker layouts and behaviors verbatim, including swipe-to-delete on food rows (deletes from Room DB, updates macro header immediately, and shows a 5-second Snackbar `[Undo]`).

### 8. App Lock Screen *(Optional — BiometricPrompt)*
- **Startup & Warm-Resume**: App Lock is **OFF by default**. When OFF, an implicit single local profile is auto-loaded on launch and `Calendar / Notes` is set as the dynamic `startDestination` (no `ProfileSetupFragment` gate). When ON, `PasscodeAuthFragment` is the dynamic `startDestination` on cold start and is pushed on warm-resume (`onStart`), **exempting** in-flight Android SAF `OpenDocument` / `CreateDocument` file pickers and external biometric prompts. If OS credentials are removed externally, App Lock self-heals by disabling itself and unlocking cleanly.
- **Chrome & Back Behavior**: Hides `Bottom Navigation Bar` and top app bar actions. Pressing Android Back on the lock screen exits/minimizes the app and **never** pops the lock screen to reveal underlying data.

### 9. Settings & Data Controls
- **App Lock Toggle**: Toggling ON checks OS credential availability (`BIOMETRIC_WEAK | DEVICE_CREDENTIAL`); if enrolled, enables immediately (or shows a setup Snackbar if no screen lock is enrolled). Toggling OFF triggers an immediate `BiometricPrompt` confirmation (or disables directly if OS credentials were unenrolled externally).
- **Cycle Baseline & Anomalies**: Numeric inputs (`tnum`) for Cycle Length (`28d` default, valid `18–60d`) and Period Duration (`5d` default, valid `1–15d`), plus explicit switches for flagged `< 18d` or `> 60d` anomaly cycles.
- **Data Management**: Action rows for `Import Historical Data` (SAF `OpenDocument`), `Backup / Restore Database` (SAF `CreateDocument` / `OpenDocument`), and preserved Nutrition Goals & CSV Export.

---

## State Patterns

| State | Surface | Treatment |
|---|---|---|
| **App Lock Off (Default/Toggled)** | App Launch | Auto-loads implicit single local profile, sets `Calendar / Notes` as dynamic `startDestination`, and bypasses lock screen entirely. |
| **App Lock On (Auth Required)** | App Lock Screen | Sets `PasscodeAuthFragment` as dynamic `startDestination` on cold start and pushes on warm-resume (exempting in-flight SAF pickers and external biometric prompts). Bottom nav & top bar are hidden; Back exits/minimizes app. Dismissing `BiometricPrompt` keeps lock screen visible with the **Unlock** button. |
| **App Lock Enable (`OFF -> ON`)** | Settings & Data | Checks `BiometricManager` (`BIOMETRIC_WEAK | DEVICE_CREDENTIAL`); enables immediately if enrolled, or keeps switch OFF with a setup Snackbar if no OS screen lock is set. |
| **App Lock Disable (`ON -> OFF`)** | Settings & Data | Launches `BiometricPrompt` immediately; canceling/error keeps switch ON without leaving Settings, while authentication flips switch OFF. |
| **Empty Calendar / No History** | Calendar / Notes | Clean month grid with today outlined (`{colors.ink-primary}`); zero period bars or dots until first log. |
| **Cold-Start Prediction (< 3 Cycles)** | Calendar / Notes | Once 1+ period is logged, projects next cycle using configurable baseline (`28d` cycle, `5d` duration) in `{colors.period-predicted}`. |
| **Anomaly Cycle (< 18d or > 60d)** | Settings & Data / Calendar | Automatically excluded from rolling 3–6 cycle average; listed in Settings with an explicit `"Include in predictions"` toggle. |
| **Invalid Cycle Baseline Bounds** | Settings & Data | Out-of-range Cycle Length (`< 18d` or `> 60d`) or Period Duration (`< 1d` or `> 15d`) shows inline `{colors.danger}` validation and prevents saving. |
| **Empty Date Cell Tap** | Unified Daily Entry Sheet | Opens with Period switch OFF, all chips unselected, and blank freeform placeholder `"Write a note for today…"`. |
| **Import Validation Error** | Historical Import Dialog | Aborts atomically with zero DB writes; displays `{colors.danger}` message with exact failing line number. |
| **Empty Import File (0 Rows)** | Historical Import Dialog | Aborts with zero DB writes and displays `"No valid records found in file."`. |
| **SAF Picker Cancelled / I/O Error** | Settings & Data | Cancelling `OpenDocument`/`CreateDocument` returns silently to `Settings & Data`; unreadable file or I/O error aborts with zero DB writes and displays `{colors.danger}` error. |
| **Import Date Conflict** | Historical Import Dialog | When imported dates overlap existing entries, prompts `[Merge Non-Empty]` or `[Overwrite Existing]` before committing. |
| **Database Restore Warning** | Settings & Data | Modal alert: `"Restoring a database backup will overwrite all current local logs. Proceed?"` with `[Cancel]` and `[Overwrite & Restore]`. |
| **Empty Meal Slot** | Nutrition | Subtle outline card with `"No items logged"` and `+ Add` text button. |
| **Skipped Macro Targets** | Macro Progress Header Card | Hides Protein/Carb/Fat gauges if user skipped macro goals, displaying only the Calorie gauge. |
| **Empty Search Query** | Food Search & Autocomplete Sheet | Displays `"Recent Foods"` (last 10 logged items) for one-tap re-logging. |
| **Nutrition Modal Validation Errors** | Log Food Quantity Modal / Custom Food Editor Screen | `Log Food Quantity Modal` disables `Save` on empty or `<= 0` quantity with inline `{colors.danger}` hint; `Custom Food Editor Screen` requires non-blank name and non-negative numeric macros before saving. |

---

## Interaction Primitives

- **Single Tap**: Open Daily Entry Sheet from calendar cell, toggle Period switch / flow state / check-in chip, switch Bottom Nav tab, log `+250ml` water.
- **Horizontal Swipe**: Paginate months on `Calendar / Notes`; shift week window on `Nutrition` week strip; swipe-left to delete food log row (with Undo).
- **Typeahead Typing**: Instant local FTS5 food autocomplete (`< 50ms`).
- **Auto-Save on Dismiss**: Dismissing the Unified Daily Entry Sheet persists changes without a multi-step confirmation flow.
- **Banned Gestures / Elements**: No pull-to-refresh (all data is local), no ads, no streak counters, no fertile-window popups, no Week/Year zoom gestures in MVP.

---

## Accessibility Floor

- **Touch Targets**: Minimum `48dp x 48dp` for every calendar day cell, check-in chip, flow segment, bottom nav item, and Nutrition button.
- **Color Contrast**: All text, icons, and confirmed period bars meet `>= 4.5:1` contrast in both light and dark themes. Predicted period bars pair `{colors.period-predicted}` fill with a dashed `{colors.period-predicted-border}` stroke so state is never communicated by color alone.
- **Screen Reader Support (TalkBack — Frozen)**: Existing `CalendarAccessibilityFormatter` and icon-button `contentDescription` attributes remain intact as a zero-regression freeze; no new dynamic TalkBack formatters or `announceForAccessibility` calls are added.
- **Dynamic Text Scaling**: Supports system font scaling up to 200% without clipping or overlapping calendar numerals, chips, or macro figures.
- **Reduce Motion**: Skips sheet slide and water wave animations; updates calendar bars and states immediately.

---

## Responsive & Platform

- **Portrait Orientation Lock**: `MainActivity` is locked to portrait orientation; unused landscape/width qualifier dimens are omitted.
- **Phones (`< 600dp`)**: Uses `{spacing.4}` (`16dp`) screen margins, full-width 7-column `Month Calendar Grid` (`{spacing.2}` outer padding), persistent `80dp` `Bottom Navigation Bar`, and full-width bottom sheets (`85vh` max height).
- **Tablets / Foldables (`>= 600dp`)**: Expands screen margins to `{spacing.5}` (`24dp`), constrains `Month Calendar Grid` and `Settings & Data` to a centered `640dp` max-width column while scaling the 7-column grid cells proportionally (`>= 48dp` touch height), constrains `Unified Daily Entry Sheet` and `Food Search & Autocomplete Sheet` to a centered `560dp` max-width sheet, and retains the 3-tab `Bottom Navigation Bar`.

---

## Key Flows

### Flow 1 (UJ-1) — Elena logs a quick morning well-being check-in
1. Elena opens MyNotes (bypassing passcode if disabled, or authenticating via PIN) and lands on **Calendar / Notes** (Month View).
2. She taps today's date cell.
3. The **Unified Daily Entry Sheet** slides up in `< 100ms`.
4. She taps the `"Well-rested"` energy/sleep chip and `"Pleasant"` mood chip, then types a brief sentence in the freeform journal canvas.
5. She taps `Done` (or swipes down to dismiss).
6. **Climax**: Today's calendar cell immediately displays `{colors.dot-wellness}` (green) and `{colors.dot-mood}` (purple-blue) dots beneath the date numeral; Elena exits in under 10 seconds.

*Failure / Empty path*: If Elena opens today's sheet and dismisses without selecting any chip or entering text, no empty record is created and no dot appears.

### Flow 2 (UJ-2) — Elena records period onset and flow intensity
1. From **Calendar / Notes**, Elena taps today's date cell.
2. At the top of the **Unified Daily Entry Sheet**, she toggles *"Period active today"* ON (flow selector appears, defaulting to `Medium`).
3. She taps the `"Cramps"` physical symptom chip.
4. She taps `Done`.
5. **Climax**: Today's calendar cell immediately renders a solid `{colors.period-confirmed}` crimson pill bar segment and a `{colors.dot-symptom}` amber dot; future predicted cycle bars recalculate dynamically.

*Edit / Toggle-off path*: Tapping a logged period day and toggling *"Period active today"* OFF removes the `PeriodLogEntity` for that date and updates the contiguous pill bar cleanly.

### Flow 3 (UJ-3) — Elena inspects projected cycle timing for upcoming travel
1. On **Calendar / Notes**, Elena swipes left (or taps the next-month chevron) to view next month.
2. She scans the grid for upcoming cycle dates.
3. **Climax**: Elena immediately identifies the projected start and end dates rendered as a distinct dashed / 30% pastel `{colors.period-predicted}` pill bar, clearly differentiated from solid confirmed past cycles.

*Cold-start & Anomaly path*: With fewer than 3 completed cycles, the projection uses Elena's Settings baseline (`28d` / `5d`). Any cycle `< 18` or `> 60` days is automatically excluded from the rolling average unless manually toggled on in Settings.

### Flow 4 (UJ-4) — Elena navigates to log lunch in the nutrition module
1. From **Calendar / Notes**, Elena taps **Nutrition** on the Bottom Navigation Bar.
2. She lands on the preserved Nutrition Dashboard with her **Horizontal Week Navigation Strip**, **Macro Progress Header Card**, **Meal Slot Cards**, and **Water Quick-Log Container Widget**.
3. She taps `+` on `Lunch` (or the **Nutrition FAB (`+`)**), types `"chick"` in the **Food Search & Autocomplete Sheet**, selects `"Chicken Breast (Cooked)"`, enters `150g` in the **Log Food Quantity Modal**, and taps `Save`.
4. She taps `+250ml` on the **Water Quick-Log Container Widget**.
5. **Climax**: Macro gauges and water ring animate immediately with zero impact on her calendar/notes state; tapping **Calendar / Notes** returns her to her exact calendar position.

*Zero-results path*: If a food search returns zero matches, the sheet surfaces `[+ Create Custom Food]` to add the item to the local library and log it.

### Flow 5 (UJ-5) — Elena migrates multi-year historical cycle data
1. Elena taps **Settings & Data** on the Bottom Navigation Bar and selects `Import Historical Data`.
2. She picks a local CSV or JSON file via the Android SAF `OpenDocument` picker (exempt from warm-resume passcode re-lock).
3. The app validates all rows atomically and opens the **Historical Import Summary Dialog**: `"Found 38 cycles, 142 notes across 2023–2026."`
4. She taps `[Confirm Import]`.
5. **Climax**: Returning to **Calendar / Notes**, past months immediately display solid confirmed cycle bars and category dots, and the rolling-average prediction engine initializes using her mature history.

*Failure / Conflict path*: If any row has a malformed date or invalid `record_type`, or if the file has 0 valid rows, the import aborts with zero writes and displays the exact error in `{colors.danger}`. If imported dates overlap existing records, a conflict prompt offers `[Merge Non-Empty]` or `[Overwrite Existing]`.

### Flow 6 (FR-12) — Elena creates and restores a full offline database backup
1. Elena opens **Settings & Data** and taps `Backup / Restore Database` → `Create Backup`.
2. She selects a destination via Android SAF `CreateDocument`; the app writes a timestamped local Room backup file and confirms completion.
3. Later, to restore from a backup file, she taps `Restore Backup`, selects the local backup via SAF `OpenDocument`, and sees the **Database Restore Warning** dialog: `"Restoring a database backup will overwrite all current local logs. Proceed?"`
4. She taps `[Overwrite & Restore]`.
5. **Climax**: The local Room database is atomically replaced from the backup file and **Calendar / Notes** and **Nutrition** immediately reflect the restored state.

*Cancel / Error path*: Tapping `[Cancel]` on the warning dialog or cancelling the SAF picker leaves existing data untouched. Unreadable or corrupt backup files abort with zero DB writes and display an inline `{colors.danger}` error.

### Flow 7 — Elena enables and disables optional App Lock
1. In **Settings & Data**, Elena toggles **App Lock** ON.
2. Since her device has a screen lock/biometric enrolled, App Lock enables immediately without an extra prompt and reveals the **"Lock app"** button.
3. On her next cold start (or warm-resume from background), **App Lock Screen** is shown without the Bottom Navigation Bar or top app bar actions and launches Android's `BiometricPrompt`; pressing Back exits/minimizes the app.
4. When she later wants to turn off the lock, she opens **Settings & Data**, toggles **App Lock** OFF, and completes the immediate `BiometricPrompt` confirmation.
5. **Climax**: App Lock is disabled; subsequent launches auto-load her local profile and land directly on **Calendar / Notes**.

---

## Inspiration & Anti-patterns

- **Lifted — Unified Daily Sheet + Hybrid Chips (Apple Journal / How We Feel)**: Pairing rapid-tap structured chips with an optional freeform text canvas inside a single per-day sheet keeps daily check-ins under 15 seconds.
- **Lifted — Continuous Pill Spans & Dot Matrix (Canopi / Amie)**: Horizontal pill bars communicate multi-day period spans across week boundaries better than isolated per-day circles, while `<= 3` status dots keep the month grid scannable.
- **Rejected — Fertile Windows & Ovulation Flowers**: Explicitly excluded per PRD §5; MyNotes tracks rhythm and well-being without conception projections or unsolicited medical advice.
- **Rejected — Streaks & Gamification**: No streak counters, badges, or guilt-inducing re-engagement notifications.
- **Rejected — Week/Year Calendar Zooming & Timestamped Micro Check-ins (MVP)**: Month View only and single-tap per-day toggleable chips for MVP; Week/Year views and multi-timestamp check-ins are deferred post-MVP.
