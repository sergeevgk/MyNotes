---
type: design-vision
title: "App Vision & UI Design Reference Specification"
created: 2026-10-31
---

# App Vision & UI Design Reference Specification

## 1. Synthesis & Recommended Design Vision

### 1.1 Calendar Grid & Day Indicators (Month View)
- **Continuous Horizontal Pill Bars:** Multi-day period durations and fertile phases span across the month grid as continuous horizontal pill bars with rounded outer endpoints.
  - **Past Confirmed Period:** Rendered with a solid fill in a primary accent color (e.g., deep rose / crimson) to clearly communicate recorded history.
  - **Future Predicted Cycle:** Rendered with a distinct visual contrast—such as a striped pattern, dashed border, or a 30% opacity pastel tint—ensuring the user never confuses projections with logged reality.
- **Category Status Dots:** Non-period events and daily notes appear directly beneath the date numeral as compact circular dots (up to 3 maximum to prevent grid clutter):
  - *Green dot:* Energy / wellness / activity note
  - *Purple / Blue dot:* Mood / emotional check-in
  - *Amber / Orange dot:* Physical symptom (headache, cramps, fatigue)

### 1.2 Note Content & Daily Entry Structure
- **Unified Daily Container:** Rather than fragmenting the day into multiple detached sticky notes, the app employs a single structured **"Daily Entry" sheet** per calendar day.
- **Hybrid Input Architecture (Chips + Freeform Text):**
  - **Top Tier (Structured Chips & Sliders):** Instant-access chips for Mood (pleasant / neutral / unpleasant), Energy level, Sleep quality, and Physical Symptoms (cramps, bloating, headache, backache).
  - **Bottom Tier (Optional Freeform Card):** An expandable text area allowing users to write unrestricted journal notes, reflections, or context.
  - **Discrete Timestamps:** Multiple micro check-ins throughout the day append to this single day container as timestamped chips.

### 1.3 Period Logging & Prediction Engine
- **Friction-Free Minimalist Logging:**
  - Default action on tapping a day: A quick toggle for **"Period started / ongoing today"** defaulting to medium flow.
  - Secondary inline selector: An immediate 4-state flow intensity control (**Spotting / Light / Medium / Heavy**).
- **Adaptive Calculation Logic:**
  - **Cold Start:** Begins with a user-configurable default cycle length (default: 28-day cycle, 5-day bleeding duration).
  - **Adaptive Maturation:** Once 3 complete cycles have been recorded, automatically transitions to a **rolling average of the last 3–6 recorded cycle lengths**, dynamically discarding statistical anomalies (e.g. cycles over 60 days unless confirmed by the user).

---

## 2. UI Concept References & Screenshot Catalog

### Concept 1: Continuous Multi-Day Pill Bars & Range Spans
*Shows how multi-day continuous periods or schedules span calendar grid cells.*

#### [Canopi — Set Date Range](https://www.lazyweb.com/flow/canopi/set-date-range)
- **Pattern:** Demonstrates horizontal range selection and multi-day highlight bars across calendar dates.
- **UI Screenshots:**
  - [Date range picker with start/end highlighted](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_canopi/compare/2025-12-17/1771268283780_t__-_13811.PNG) (Step 1)
  - [Continuous range spanning across calendar cells](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_canopi/compare/2025-12-17/1771268288019_t__-_13812.PNG) (Step 2)
  - [Active range confirmation banner](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_canopi/compare/2025-12-17/1771268289314_t__-_13813.PNG) (Step 3)

#### [Amie — Create Scheduled Todo](https://www.lazyweb.com/flow/amie/create-scheduled-todo)
- **Pattern:** Displays scheduled tasks and multi-hour or multi-day items as color-coded pill blocks placed directly within the calendar view.
- **UI Screenshots:**
  - [Calendar view with colored event blocks and todo badges](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_amie/compare/2025-12-17/1771269078240_t__-_13208.PNG) (Step 1)
  - [Date-time picker modal for scheduled task](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_amie/compare/2025-12-17/1771269080527_t__-_13213.PNG) (Step 2)
  - [Task entry sheet with inline metadata controls](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_amie/compare/2025-12-17/1771269084551_t__-_13214.PNG) (Step 3)

---

### Concept 2: Daily Grid & Month-Level Aggregation
*Shows how high-density monthly overviews display daily logs, dots, and check-in statuses.*

#### [One Year — View Daily Grid](https://www.lazyweb.com/flow/one-year/view-daily-grid)
- **Pattern:** Full-month / full-year compact grid layout where each daily cell indicates logged status and memory presence without clutter.
- **UI Screenshots:**
  - [Compact multi-day grid view with filled vs empty states](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_one_year/compare/2025-12-18/1771178621698_t__-_16439.PNG) (Step 1)
  - [Detailed day inspection modal triggered from grid cell](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_one_year/compare/2025-12-18/1771178622020_t__-_16440.PNG) (Step 2)

#### [How We Feel — View Monthly Breakdown](https://www.lazyweb.com/flow/how-we-feel/view-monthly-breakdown)
- **Pattern:** Aggregated monthly analytics presenting emotional/symptom check-ins across the month with high-contrast colored indicators.
- **UI Screenshots:**
  - [Monthly overview with categorized emotion breakdown](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_how_we_feel/tabs/compare/2026-08-17/1786960545210_01_org.howwefeel.HowWeFeel-Moodmeter-20260817T092828Z-cap-tab-analyze-1786959669.png) (Step 1)
  - [Monthly date-range selector and review intro](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_how_we_feel/compare/2025-12-17/1771178400982_t__-_15869.PNG) (Step 4)

---

### Concept 3: Structured Daily Check-In & Tag/Chip Selection
*Shows how predefined chips (symptoms, mood, energy) combine with fast tagging.*

#### [How We Feel — Save a Check In](https://www.lazyweb.com/flow/how-we-feel/save-a-check-in)
- **Pattern:** Industry reference for multi-level check-ins: valence/energy quadrant selection -> fine-grained emotional & symptom chips -> contextual tags.
- **UI Reference:** [Flow Link](https://www.lazyweb.com/flow/how-we-feel/save-a-check-in)

#### [Apple Journal — Log Mood](https://www.lazyweb.com/flow/apple-journal/log-mood)
- **Pattern:** Horizontal feeling slider combined with descriptive mood/symptom chips and contextual association.
- **UI Screenshots:**
  - [Mood slider interface with discrete emotion states](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_apple_journal/compare/2025-12-15/1771136405210_t__-_11750.PNG) (Step 1)
  - [Granular descriptive emotion tag chips](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_apple_journal/compare/2025-12-15/1771136406003_t__-_11751.PNG) (Step 2)
  - [Contributing factor chips (Health, Sleep, Social, Work)](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_apple_journal/compare/2025-12-15/1771136406835_t__-_11752.PNG) (Step 3)

#### [Craft — Configure Tags](https://www.lazyweb.com/flow/craft/configure-tags)
- **Pattern:** Clean tag management list with custom color coding and hierarchy.
- **UI Screenshots:**
  - [Tag configuration sheet with colored pill badges](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_craft/compare/2025-12-17/1771177952436_t__-_14532.PNG) (Step 1)
  - [Tag details and color palette assignment](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_craft/compare/2025-12-17/1771177971368_t__-_14547.PNG) (Step 2)

#### [Remind Me Faster — Learn Tags and Urgent](https://www.lazyweb.com/flow/remind-me-faster/learn-tags-and-urgent)
- **Pattern:** Inline chip tagging (`#tag`) with instant toggle behavior.
- **UI Screenshots:**
  - [Fast entry view with active tag chips](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_remind_me_faster/compare/2025-12-19/1771179011553_t__-_17193.PNG) (Step 1)
  - [Tag selector and priority toggles](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_remind_me_faster/compare/2025-12-19/1771179035261_t__-_17228.PNG) (Step 2)

---

### Concept 4: Note Entry Sheet & Freeform Composition
*Shows how the note composer presents text entry, attachments, and metadata.*

#### [Apple Journal — Create Entry & Journal Entry](https://www.lazyweb.com/flow/apple-journal/create-entry)
- **Pattern:** Daily sheet combining automatic metadata (date, location, health stats) with clean typography for freeform reflection.
- **UI Screenshots:**
  - [Journal entry list with dated cards and prompt suggestions](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_apple_journal/compare/2025-12-15/1771136399120_t__-_11742.PNG) (Step 1)
  - [Composer sheet with date stamp and blank text canvas](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_apple_journal/compare/2025-12-15/1771136401324_t__-_11744.PNG) (Step 2)
  - [Rich composer with attached tags and images](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/39z_apple-journal/compare/!entry-composer_step-6/2025_05_18_17-13-02_77876F53.png) (Step 3)

---

### Concept 5: Rapid Discrete State Selection & Flow Intensity
*Shows minimal-tap category and quantity selectionsheets.*

#### [Days — Set Event Category](https://www.lazyweb.com/flow/days/set-event-category)
- **Pattern:** Bottom modal with icon + title category options, ideal for setting period status (*Started*, *Ongoing*, *Ended*).
- **UI Screenshots:**
  - [Event summary card with category link](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_days/compare/2025-12-17/1771178051004_t__-_14680.PNG) (Step 1)
  - [Category selector sheet with icon items and active checkmark](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_days/compare/2025-12-17/1771178062511_t__-_14688.PNG) (Step 2)

#### [Alyx — Open Log Picker & Log Item](https://www.lazyweb.com/flow/alyx/log-espresso-shot)
- **Pattern:** Quick action sheet for discrete dose/quantity logging with minimal taps.
- **UI Screenshots:**
  - [Quick log sheet overlay with category icons](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_alyx/compare/2025-12-17/1771177678634_t__-_13178.PNG) (Step 2)
  - [Discrete quantity and intensity level picker](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_alyx/compare/2025-12-17/1771177681156_t__-_13180.PNG) (Step 4)

---

### Concept 6: Historical Trends, Rolling Averages & Streaks
*Shows how rolling statistics, trends, and progress intervals are visualised.*

#### [Eufy Life — View Trends](https://www.lazyweb.com/flow/eufy-life/view-trends)
- **Pattern:** Visual representation of metrics over rolling time periods (Day / Week / Month / Year) with baseline comparison lines.
- **UI Screenshots:**
  - [Metric dashboard with primary stat and trend indicator](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_eufy_life/compare/2025-11-23/1771270922091_t__-_10977.PNG) (Step 1)
  - [Historical trend curve over consecutive cycles/months](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_eufy_life/compare/2025-11-23/1771270923757_t__-_10979.PNG) (Step 2)
  - [Detailed breakdown comparing current period with rolling average](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_eufy_life/compare/2025-11-23/1771270925860_t__-_10980.PNG) (Step 3)

#### [Andante — View Stats and Streak](https://www.lazyweb.com/flow/andante/view-stats-and-streak)
- **Pattern:** Cumulative streak counting and session interval tracking across days.
- **UI Screenshots:**
  - [Streak counter and daily consistency breakdown](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_andante/compare/2025-12-17/1771177709571_t__-_13254.PNG) (Step 1)
  - [Calendar consistency heat grid showing logged day clusters](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_andante/compare/2025-12-17/1771177710222_t__-_13255.PNG) (Step 2)

---

### Concept 7: Calendar View Switching (Month / Week / Agenda)
*Shows smooth toggling between calendar zoom levels.*

#### [Amie — Switch Calendar View](https://www.lazyweb.com/flow/amie/switch-calendar-view)
- **Pattern:** View switcher toggling between monthly grid, 3-day view, and focused daily agenda.
- **UI Screenshots:**
  - [Full month grid overview with compact date cells](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_amie/compare/2025-12-17/1771269078240_t__-_13208.PNG) (Step 1)
  - [View selector menu (Month / Week / Day)](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_amie/compare/2025-12-17/1771269078862_t__-_13209.PNG) (Step 2)
  - [Focused schedule view with hourly timeblocks](https://zlfyzdmohcskkucuunmk.supabase.co/storage/v1/object/public/screenshots/uploaded_amie/compare/2025-12-17/1771269079299_t__-_13210.PNG) (Step 3)
