# Spine Pair Review — MyNotes (MyFoodTracker)

## Overall verdict
The updated `DESIGN.md` + `EXPERIENCE.md` spine pair is **well-structured and largely ready for downstream architecture and story-dev**, with complete color/spacing/shape token definitions, verbatim UJ-1–UJ-5 flow coverage, and clean domain isolation between **Calendar / Notes** and **Nutrition**. The main gaps are missing component specs for **Passcode Lock Screen** and **Settings & Data** controls (despite being in IA and `.memlog.md`), minor Nutrition component naming drift between the two spines, and a missing Key Flow for **FR-12 (Backup & Restore)**.

## 1. Flow coverage — adequate
Checked `EXPERIENCE.md` `## Key Flows` against `prd-MyFoodTracker-2026-10-31/prd.md` (UJ-1 through UJ-5, FR-1 through FR-14) and `.memlog.md`. All 5 User Journeys (UJ-1–UJ-5) have matching flows with named protagonist (Elena), numbered steps, climax beats, and failure/empty/edge paths.

### Findings
- **[medium]** `FR-12: Full Offline Backup and Export` (backup creation and overwrite-restore) has no dedicated Key Flow, even though it is a named FR in `prd.md` §4.4 and appears in `EXPERIENCE.md` IA (`Settings & Data`) and `State Patterns` (`Database Restore Warning`) (`EXPERIENCE.md` §Key Flows). *Fix:* Add Flow 6 covering timestamped backup export and overwrite-restore confirmation/cancel.
- **[low]** Optional Passcode Lock (`prd.md` §9 OQ-2, `.memlog.md` Reviewer Gate note) is only mentioned parenthetically in Flow 1 step 1 without a dedicated flow or step-by-step PIN enable/disable/lock-failure path (`EXPERIENCE.md` §Key Flows, Flow 1). *Fix:* Add a short Passcode Lock & Settings Toggle flow (or expand Flow 1's auth/failure branch).

## 2. Token completeness — strong
Checked all YAML frontmatter keys in `DESIGN.md` against `references/design-md-spec.md` and verified every `{path.to.token}` reference across both `DESIGN.md` and `EXPERIENCE.md`. All 20 light color tokens have matching `-dark` hex pairs, `typography` uses `note:` for native Android/Material 3 dynamic type, `rounded` and `spacing` scales are complete, `>= 4.5:1` contrast targets are stated in both spines, and every `{...}` token reference resolves.

### Findings
- None.

## 3. Component coverage — thin
Cross-checked every component named in `DESIGN.md` (`components:` frontmatter and `## Components`) and `EXPERIENCE.md` (`## Information Architecture`, `## Component Patterns`, `## Key Flows`). Core Calendar/Notes components (`Bottom Navigation Bar`, `Month Calendar Grid`, `Continuous Period Pill Bar`, `Category Status Dots`, `Unified Daily Entry Sheet`, `Historical Import Summary Dialog`) have full visual and behavioral specs in both spines.

### Findings
- **[high]** **Passcode Lock Screen** components (`4-digit PIN Pad`, `Profile Selector`, `Unlock Action`) and **Settings & Data** controls (`Passcode Lock Toggle`, `Cycle Baseline Inputs`, `Anomaly Inclusion List/Toggle`, `Backup / Restore Database`, `Nutrition Goals & CSV Export`) are listed in `EXPERIENCE.md` (`## Information Architecture`), but have no visual spec in `DESIGN.md` (`components:` or `## Components`) and no behavioral rules in `EXPERIENCE.md` (`## Component Patterns`). *Fix:* Add visual specs for Passcode Lock Screen and Settings rows/toggles in `DESIGN.md`, and behavioral rules in `EXPERIENCE.md` `## Component Patterns`.
- **[medium]** `Macro Progress Header Card` (`macro-progress-card`) has a visual spec in `DESIGN.md` (`components:` and `## Components` §7) but no behavioral entry in `EXPERIENCE.md` (`## Component Patterns` §7). *Fix:* Add a behavioral bullet for `Macro Progress Header Card` (reactive updates on log/delete and hiding P/C/F gauges when macro targets are skipped).
- **[medium]** Preserved Nutrition surfaces/components listed in `EXPERIENCE.md` (`## Information Architecture`) — `Log Food Quantity Modal`, `Custom Food Editor Screen`, `Meal Slot Cards`, and `Nutrition FAB (+)` — lack entries in both `DESIGN.md` `## Components` and `EXPERIENCE.md` `## Component Patterns`. *Fix:* Add brief preserved-module entries for these components in both spines, or explicitly state that they inherit existing MyFoodTracker layouts verbatim.

## 4. State coverage — adequate
Walked all 9 IA surfaces in `EXPERIENCE.md` (`## Information Architecture`) against `## State Patterns` and `## Component Patterns`. Core Calendar, Passcode, Import, and primary Nutrition states are covered.

### Findings
- **[medium]** Secondary Nutrition modals (`Log Food Quantity Modal`, `Custom Food Editor Screen`) have no entries in `EXPERIENCE.md` (`## State Patterns`) for initial/empty, focus, or validation error states. *Fix:* Add state treatments for invalid/zero quantity and missing custom food name/macros.
- **[low]** `Settings & Data` and `Historical Import Summary Dialog` lack explicit state treatments for: (a) invalid Cycle Baseline input bounds, (b) Android SAF file picker cancelled / file unreadable I/O error, and (c) empty import file with 0 valid rows (`EXPERIENCE.md` `## State Patterns`). *Fix:* Add these edge states to `## State Patterns`.
- **[low]** `Passcode Lock Screen` covers passcode-off, passcode-on, and incorrect PIN, but omits first-time PIN setup/confirmation, disabling PIN, and multi-profile selection states (`EXPERIENCE.md` `## State Patterns`). *Fix:* Document PIN setup/disable confirmation and profile-selector states.

## 5. Visual reference coverage — adequate
Checked `ux-MyFoodTracker-2026-09-06` for `mockups/`, `wireframes/`, and `imports/` directories. None exist in the workspace (only `.memlog.md`, `DESIGN.md`, `EXPERIENCE.md`), so there are zero orphan files and zero broken local links.

### Findings
- **[low]** No local mockups/wireframes exist in the workspace, and the external screenshot URLs in `DESIGN_VISION_AND_REFERENCES.md` are not linked inline at the corresponding component sections (only reference app names appear in `EXPERIENCE.md` `## Inspiration & Anti-patterns`). *Fix:* Acceptable for a text-only spine update; if `mockups/` are added later, link each inline at its relevant section and include a `Spine wins on conflict` note.

## 6. Bloat & overspecification — strong
Both `DESIGN.md` and `EXPERIENCE.md` are concise, tabular, and decision-oriented. `DESIGN.md` uses editorial voice appropriately in `## Brand & Style`; `EXPERIENCE.md` avoids decorative prose and does not restate PRD personas or scope.

### Findings
- None.

## 7. Inheritance discipline — adequate
Verified `sources` frontmatter in `EXPERIENCE.md` (`prd-MyFoodTracker-2026-10-31/prd.md`, `addendum.md`, `DESIGN_VISION_AND_REFERENCES.md`), UJ titles, glossary alignment, component naming, and token cross-references. All `sources` paths resolve, all UJ-1–UJ-5 titles are verbatim, and all `{colors.*}`, `{rounded.*}`, `{spacing.*}` references in `EXPERIENCE.md` resolve to `DESIGN.md`.

### Findings
- **[medium]** Preserved Nutrition component names drift across sections: `Horizontal Week Navigation Strip` (`DESIGN.md` §7) vs `Horizontal Week Strip` (`EXPERIENCE.md` IA) vs `Week-Day Horizontal Slider` (`EXPERIENCE.md` §7); `Food Search & Autocomplete Sheet` (`DESIGN.md` §7, `EXPERIENCE.md` IA) vs `Search Autocomplete List` (`EXPERIENCE.md` §7); `Water Quick-Log Container Widget` (`DESIGN.md` §7) vs `Quick Water Widget` (`EXPERIENCE.md` IA) vs `Quick-Add Water Widget` (`EXPERIENCE.md` §7). *Fix:* Standardize on one exact component name per widget across both spines.
- **[low]** Minor chip-to-schema mapping difference: `DESIGN.md` §5 and `prd.md` FR-6 define Energy & Sleep chips as `Well-rested`, `Tired`, `High energy`, `Low energy`, whereas `addendum.md` §1.1 `DailyEntryEntity` defines `energyLevel: high | moderate | low | exhausted` and `sleepQuality: well_rested | average | poor`. *Fix:* Note the chip-to-entity mapping explicitly in `EXPERIENCE.md` `## Component Patterns` §5 or `addendum.md` §1.1.

## 8. Shape fit — adequate
`DESIGN.md` follows the exact 8-section canonical order (`Brand & Style` → `Colors` → `Typography` → `Layout & Spacing` → `Elevation & Depth` → `Shapes` → `Components` → `Do's and Don'ts`). `EXPERIENCE.md` includes all 8 required default sections plus `## Inspiration & Anti-patterns`, which earns its place from `DESIGN_VISION_AND_REFERENCES.md` and `prd.md` §5.

### Findings
- **[low]** `EXPERIENCE.md` (`## Foundation`) states the app is "optimized for phones and tablet/foldable layouts" and `DESIGN.md` (`## Layout & Spacing`) specifies tablet/foldable margins (`{spacing.5}`), but `EXPERIENCE.md` omits a `## Responsive` section specifying how the 7-column Month Calendar Grid, Bottom Navigation Bar (vs. Navigation Rail), and Unified Daily Entry Sheet adapt on wider screens. *Fix:* Add a brief `## Responsive` section to `EXPERIENCE.md` (or scope `## Foundation` to phone-only if tablet/foldable is deferred).

## Mechanical notes
- `DESIGN.md` frontmatter `components:` defines 10 component keys (`bottom-nav-bar`, `month-calendar-grid`, `period-pill-confirmed`, `period-pill-predicted`, `category-dot`, `daily-entry-sheet`, `historical-import-dialog`, `macro-progress-card`, `water-quick-log`, `food-search-sheet`); `Horizontal Week Navigation Strip` is in `## Components` §7 without a matching `components:` frontmatter key.
- `prd.md` UJ-1 prose still mentions `"Rested"` / `"Good"` while `prd.md` FR-6, `DESIGN.md` §5, and `EXPERIENCE.md` Flow 1 consistently use `"Well-rested"` / `"Pleasant"`.
