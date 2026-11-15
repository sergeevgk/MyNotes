---
name: MyNotes
description: Local-first, privacy-first personal well-being journal and period tracker, with preserved Nutrition (MyFoodTracker) module. Clean, calm, Material Design 3 aligned.
status: final
created: 2026-09-06
updated: 2026-11-13
colors:
  surface-base: '#FAF8F5'
  surface-raised: '#FFFFFF'
  surface-subtle: '#F3EFEA'
  ink-primary: '#1E1B18'
  ink-secondary: '#6B635B'
  ink-disabled: '#A9A198'
  border-hairline: '#E7E1D8'
  period-confirmed: '#B8324F'
  period-confirmed-ink: '#FFFFFF'
  period-predicted: '#F2D5DC'
  period-predicted-border: '#C96B82'
  dot-wellness: '#4E8C6F'
  dot-mood: '#6E72B5'
  dot-symptom: '#D4833B'
  dot-note: '#8C847B'
  danger: '#BA1A1A'
  surface-base-dark: '#161412'
  surface-raised-dark: '#211E1B'
  surface-subtle-dark: '#2B2723'
  ink-primary-dark: '#F3EFEA'
  ink-secondary-dark: '#A69E95'
  ink-disabled-dark: '#5C554E'
  border-hairline-dark: '#332E29'
  period-confirmed-dark: '#D9536F'
  period-confirmed-ink-dark: '#1E1B18'
  period-predicted-dark: '#4A2530'
  period-predicted-border-dark: '#D97B93'
  dot-wellness-dark: '#6DB391'
  dot-mood-dark: '#9397D6'
  dot-symptom-dark: '#E59F5E'
  dot-note-dark: '#A69E95'
  danger-dark: '#FFB4AB'
  # Preserved Nutrition Tab Tokens
  accent-primary: '#1B4D3E'
  accent-secondary: '#2D6A4F'
  accent-highlight: '#E9C46A'
  water-primary: '#0288D1'
  water-surface: '#E1F5FE'
  accent-primary-dark: '#2D6A4F'
  accent-secondary-dark: '#52B788'
  accent-highlight-dark: '#F4A261'
  water-primary-dark: '#29B6F6'
  water-surface-dark: '#002F4B'
typography:
  headline:
    note: 'Android Headline Small / Medium · System Roboto/Inter · Tabular figures (tnum) for macro and cycle numbers'
  title:
    note: 'Android Title Medium (16sp SemiBold) · Month headers, sheet dates, meal slots'
  body:
    note: 'Android Body Large / Medium (16sp / 14sp Regular) · Freeform journal canvas, chips, search'
  caption:
    note: 'Android Label Small / Body Small (12sp Medium) · Weekday headers, dot legends, tabular macro readouts (tnum)'
rounded:
  sm: 8px
  md: 12px
  lg: 16px
  xl: 28px
  full: 9999px
spacing:
  '1': 4px
  '2': 8px
  '3': 12px
  '4': 16px
  '5': 24px
  '6': 32px
components:
  bottom-nav-bar:
    background: '{colors.surface-raised}'
    borderTop: '{colors.border-hairline}'
    activeIndicator: '{colors.period-predicted}'
    activeInk: '{colors.period-confirmed}'
    inactiveInk: '{colors.ink-secondary}'
    height: 80px
  month-calendar-grid:
    background: '{colors.surface-base}'
    cellRadius: '{rounded.sm}'
    todayOutline: '{colors.ink-primary}'
    cellGap: '{spacing.1}'
    padding: '{spacing.2}'
  period-pill-confirmed:
    background: '{colors.period-confirmed}'
    ink: '{colors.period-confirmed-ink}'
    radius: '{rounded.full}'
    height: 20px
  period-pill-predicted:
    background: '{colors.period-predicted}'
    border: '{colors.period-predicted-border}'
    radius: '{rounded.full}'
    height: 20px
  category-dot:
    size: 6px
    gap: '{spacing.1}'
    radius: '{rounded.full}'
    wellness: '{colors.dot-wellness}'
    mood: '{colors.dot-mood}'
    symptom: '{colors.dot-symptom}'
    note: '{colors.dot-note}'
  daily-entry-sheet:
    background: '{colors.surface-raised}'
    radiusTop: '{rounded.lg}'
    padding: '{spacing.4}'
    chipRadius: '{rounded.sm}'
    chipInactiveBg: '{colors.surface-subtle}'
    periodActiveBg: '{colors.period-predicted}'
  historical-import-dialog:
    background: '{colors.surface-raised}'
    radius: '{rounded.lg}'
    padding: '{spacing.5}'
    confirmBg: '{colors.period-confirmed}'
    errorInk: '{colors.danger}'
  macro-progress-card:
    background: '{colors.surface-raised}'
    border: '{colors.border-hairline}'
    radius: '{rounded.md}'
    primaryGauge: '{colors.accent-primary}'
    highlightGauge: '{colors.accent-highlight}'
  water-quick-log:
    background: '{colors.water-surface}'
    buttonBg: '{colors.water-primary}'
    radius: '{rounded.md}'
    padding: '{spacing.4}'
  food-search-sheet:
    background: '{colors.surface-raised}'
    radiusTop: '{rounded.lg}'
    inputRadius: '{rounded.sm}'
    padding: '{spacing.4}'
  horizontal-week-strip:
    selectedBg: '{colors.accent-primary}'
    unselectedInk: '{colors.ink-secondary}'
    radius: '{rounded.xl}'
    gap: '{spacing.2}'
  passcode-lock-screen:
    background: '{colors.surface-base}'
    pinDotEmpty: '{colors.border-hairline}'
    pinDotFilled: '{colors.period-confirmed}'
    pinDotError: '{colors.danger}'
    keyBg: '{colors.surface-raised}'
    keyInk: '{colors.ink-primary}'
    keyRadius: '{rounded.full}'
  settings-list:
    background: '{colors.surface-base}'
    rowBg: '{colors.surface-raised}'
    border: '{colors.border-hairline}'
    radius: '{rounded.md}'
    padding: '{spacing.4}'
    switchActive: '{colors.period-confirmed}'
    dangerInk: '{colors.danger}'
---

# DESIGN.md: MyNotes Visual Identity & Token Specifications

## Brand & Style

**MyNotes** (formerly MyFoodTracker) is a local-first, privacy-first personal well-being journal and period tracker, with the complete **Nutrition / MyFoodTracker** module preserved intact as a dedicated secondary tab. Unlike contemporary health and habit apps that crowd screens with ads, paywalls, gamified streaks, or pseudo-clinical fertility preaching, MyNotes is built for calm clarity and user sovereignty.

The visual language pairs Material Design 3 structure with soft, warm paper-like undertones (`{colors.surface-base}` `#FAF8F5` light / `#161412` dark). On the primary **Calendar / Notes** surface, quiet neutral surfaces let two disciplined visual signals carry meaning at a glance: horizontal **Period Pill Bars** (solid deep rose for confirmed history, 30% pastel with dashed border for projections) and compact **Category Status Dots** (at most 3 per day). On the **Nutrition** tab, the established Bio-Green (`#1B4D3E`) and Ocean Blue (`#0288D1`) palette remains unchanged for zero regression.

## Colors

The color system separates warm journaling surfaces, understated cycle indicators, and preserved nutrition accents, calibrated for `>= 4.5:1` contrast in both light and dark modes.

### Warm Surfaces & Inks (App-Wide)
- **Canvas Base (`{colors.surface-base}` `#FAF8F5` light / `{colors.surface-base-dark}` `#161412` dark)**: Warm off-white linen and deep warm charcoal. Reduces eye strain compared to sterile `#FFFFFF` or blue-tinted grays.
- **Container Raised (`{colors.surface-raised}` `#FFFFFF` light / `{colors.surface-raised-dark}` `#211E1B` dark)**: Elevated surface for the bottom navigation bar, Daily Entry Sheet, dialogs, and Nutrition cards.
- **Surface Subtle (`{colors.surface-subtle}` `#F3EFEA` light / `{colors.surface-subtle-dark}` `#2B2723` dark)**: Tonal fill for unselected check-in chips, today's cell wash, and freeform journal editor cards.
- **Inks (`{colors.ink-primary}` `#1E1B18` light / `{colors.ink-primary-dark}` `#F3EFEA` dark; `{colors.ink-secondary}` `#6B635B` light / `{colors.ink-secondary-dark}` `#A69E95` dark; `{colors.ink-disabled}` `#A9A198` light / `{colors.ink-disabled-dark}` `#5C554E` dark)**: Warm-neutral text hierarchy.
- **Border Hairline (`{colors.border-hairline}` `#E7E1D8` light / `{colors.border-hairline-dark}` `#332E29` dark)**: `1dp` dividers and subtle cell/card boundaries.
- **Danger (`{colors.danger}` `#BA1A1A` light / `{colors.danger-dark}` `#FFB4AB` dark)**: Reserved strictly for destructive confirmations (delete food log, overwrite DB restore) and validation errors (incorrect passcode, malformed import row).

### Period & Rhythm Tokens (Calendar / Notes)
- **Period Confirmed (`{colors.period-confirmed}` `#B8324F` light / `{colors.period-confirmed-dark}` `#D9536F` dark)**: Deep rose/crimson. Used for confirmed period pill bars, active period toggle state, and primary Calendar/Notes actions. Paired with `{colors.period-confirmed-ink}` (`#FFFFFF` light / `#1E1B18` dark).
- **Period Predicted (`{colors.period-predicted}` `#F2D5DC` light / `{colors.period-predicted-dark}` `#4A2530` dark)** with **Predicted Border (`{colors.period-predicted-border}` `#C96B82` light / `{colors.period-predicted-border-dark}` `#D97B93` dark)**: Soft ~30% opacity rose pastel fill paired with a `1dp` dashed border so projected cycles are unmistakably distinct from logged history.

### Category Status Dots (Calendar / Notes, max 3 per cell)
- **Wellness (`{colors.dot-wellness}` `#4E8C6F` light / `{colors.dot-wellness-dark}` `#6DB391` dark)**: Muted sage green — sleep quality, energy level, or general wellness chips.
- **Mood (`{colors.dot-mood}` `#6E72B5` light / `{colors.dot-mood-dark}` `#9397D6` dark)**: Muted indigo/purple-blue — emotional check-in (`Pleasant`, `Neutral`, `Unpleasant`).
- **Symptom (`{colors.dot-symptom}` `#D4833B` light / `{colors.dot-symptom-dark}` `#E59F5E` dark)**: Warm amber/orange — physical symptoms (`Cramps`, `Headache`, `Bloating`, `Backache`, `Tender breasts`).
- **Note (`{colors.dot-note}` `#8C847B` light / `{colors.dot-note-dark}` `#A69E95` dark)**: Warm neutral — freeform journal text logged without category chips.

### Preserved Nutrition Tab Tokens (`Nutrition` Tab Only)
- **Accent Primary (`{colors.accent-primary}` `#1B4D3E` light / `{colors.accent-primary-dark}` `#2D6A4F` dark)**: Deep Emerald Bio-Green for Nutrition FABs, calorie gauges, and week-strip selected day pills.
- **Accent Secondary (`{colors.accent-secondary}` `#2D6A4F` light / `{colors.accent-secondary-dark}` `#52B788` dark)**: Supporting nutrition green.
- **Accent Highlight (`{colors.accent-highlight}` `#E9C46A` light / `{colors.accent-highlight-dark}` `#F4A261` dark)**: Warm Amber/Gold for carbohydrate and energy indicators.
- **Water Primary (`{colors.water-primary}` `#0288D1` light / `{colors.water-primary-dark}` `#29B6F6` dark)** & **Water Surface (`{colors.water-surface}` `#E1F5FE` light / `{colors.water-surface-dark}` `#002F4B` dark)**: Dedicated exclusively to water intake widgets and `+250ml` quick-log controls.

Avoid: Neon colors, multi-stop gradients, fertile-window/ovulation colors, ad banners, or loud red empty-state banners.

## Typography

Text hierarchy follows Material Design 3 type scales using system Roboto/Inter fonts, supporting dynamic text scaling up to 200%.

- **Headline Small (`24sp`, Medium)**: Month-year calendar header (`November 2026`), Nutrition daily calorie totals, and Settings screen title.
- **Title Medium (`16sp`, SemiBold)**: Daily Entry Sheet date header (`Tuesday, Nov 3, 2026`), section headers (`Period`, `Check-in`, `Journal`), and Nutrition meal slot headers (`Breakfast`, `Lunch`, `Dinner`).
- **Body Large (`16sp`, Regular)**: Freeform journal text canvas (generous `1.5` line height for comfortable reading/writing), search inputs, and settings labels.
- **Body Medium (`14sp`, Regular/Medium)**: Calendar day numerals, check-in chip labels, and 4-state flow selector labels.
- **Body Small / Label Small (`12sp`, Medium, Monospace `tnum`)**: Weekday column headers (`M T W T F S S`), import summary counts, and numerical macro/cycle readouts (`Calories: 450 kcal`, `28d cycle`) using `fontFeatureSettings = "tnum"` so digits never jump during updates.

## Layout & Spacing

Spacing uses a standardized 4dp grid (`4dp`, `8dp`, `12dp`, `16dp`, `24dp`, `32dp`).

- **Screen Margins**: `{spacing.4}` (`16dp`) horizontal padding on phone surfaces; `{spacing.5}` (`24dp`) on tablet/foldable surfaces.
- **Bottom Navigation Bar**: Persistent `80dp` Material 3 navigation bar anchoring the 3 top-level destinations.
- **Month Calendar Grid**: Full-width 7-column grid with `{spacing.1}` (`4dp`) cell gutters and `{spacing.2}` (`8dp`) outer horizontal padding; each day cell maintains at least `48dp` touch height.
- **Daily Entry Sheet & Modals**: Max height `85vh` with `{spacing.4}` (`16dp`) internal padding and `{spacing.3}` (`12dp`) vertical spacing between tiers (Period → Check-in Chips → Freeform Journal).
- **Nutrition Card Spacing**: `{spacing.3}` (`12dp`) vertical gap between meal slot cards; `{spacing.2}` (`8dp`) horizontal padding between week-strip pills.

## Elevation & Depth

MyNotes relies on warm tonal layering and `1dp` hairline borders over heavy drop shadows for crisp offline rendering.

- **Level 0 (Flat)**: `{colors.surface-base}` canvas and calendar grid cells (`0dp`).
- **Level 1 (Container)**: `{colors.surface-raised}` cards, meal slots, and macro progress containers with `1dp` `{colors.border-hairline}` border (`1dp` tonal elevation).
- **Level 2 (Navigation & Overlays)**: Bottom navigation bar, Unified Daily Entry Sheet, Food Search & Autocomplete Sheet, and Historical Import Summary Dialog (`3dp` tonal elevation with subtle ambient shadow).

## Shapes

- **`{rounded.sm}` (`8px`)**: Check-in chips, 4-state flow segment buttons, calendar day selection highlights, input text fields, and food list rows.
- **`{rounded.md}` (`12px`)**: Freeform journal card container, Nutrition meal slot cards, water widget, macro progress cards, and Settings grouped preference cards.
- **`{rounded.lg}` (`16px`)**: Bottom sheet top corners (Unified Daily Entry Sheet, Food Search & Autocomplete Sheet) and modal dialogs (Historical Import Summary Dialog).
- **`{rounded.xl}` (`28px`)**: Nutrition Floating Action Buttons (FAB) and week-strip date pills.
- **`{rounded.full}` (`9999px`)**: Continuous Period Pill Bar outer endpoints and circular Category Status Dots.

## Components

### 1. Bottom Navigation Bar
- **Surface**: `{colors.surface-raised}` (`80dp` height) with top `1dp` `{colors.border-hairline}` divider.
- **Items**: 3 destinations — **Calendar / Notes** (calendar/journal icon), **Nutrition** (utensils/macro icon), **Settings & Data** (gear icon).
- **Active State**: Pill indicator in `{colors.period-predicted}` with `{colors.period-confirmed}` icon and `{colors.ink-primary}` label. Inactive items use `{colors.ink-secondary}`.

### 2. Month Calendar Grid
- **Surface**: `{colors.surface-base}` with `16sp`–`24sp` month/year header, previous/next chevron buttons, and horizontal swipe pagination.
- **Cells**: 7-column grid (Monday or Sunday start per locale). Each cell stacks: (1) date numeral (`14sp`), (2) horizontal Period Pill Bar slot (`20dp` height), and (3) Category Status Dots row (`6dp` dots).
- **Today Indicator**: Subtle `{colors.surface-subtle}` fill with `1.5dp` `{colors.ink-primary}` ring/outline around the date numeral.

### 3. Continuous Period Pill Bar
- **Confirmed Span**: Solid `{colors.period-confirmed}` bar (`20dp` height) spanning contiguous period days. Outer start/end days use `{rounded.full}` endpoints; middle days connect flush (`0px` inner corners). Week-boundary wraps break cleanly at the row edge and resume on the next row.
- **Predicted Span**: `{colors.period-predicted}` fill (`~30%` rose pastel) with a `1dp` dashed `{colors.period-predicted-border}` stroke, using identical outer-pill geometry so projections are never confused with confirmed history.

### 4. Category Status Dots
- **Layout**: Centered horizontal row directly beneath the period bar slot, `6dp` circular dots (`{rounded.full}`) with `{spacing.1}` (`4dp`) gap.
- **Mapping & Cap**: Maximum **3 dots** per cell — `{colors.dot-wellness}` (wellness/sleep/energy), `{colors.dot-mood}` (mood), `{colors.dot-symptom}` (physical symptoms), or `{colors.dot-note}` (neutral dot when only freeform text exists).

### 5. Unified Daily Entry Sheet
- **Surface**: Modal bottom sheet (`{rounded.lg}` top corners, `{colors.surface-raised}`, max `85vh`).
- **Header**: Formatted date (`Tuesday, Nov 3, 2026`) in Title Medium and a `Done` / `Save` text action in `{colors.period-confirmed}`.
- **Tier 1 — Period & Flow**: Top card with instant *"Period active today"* switch. When active, reveals a 4-state segmented flow selector (`Spotting`, `Light`, `Medium` [default], `Heavy`) with `{rounded.sm}` segments.
- **Tier 2 — Quick Check-in Chips**: Grouped rows of single-tap toggleable chips (`{rounded.sm}`) for **Mood** (`Pleasant`, `Neutral`, `Unpleasant`), **Energy & Sleep** (`Well-rested`, `Tired`, `High energy`, `Low energy`), and **Physical Symptoms** (`Cramps`, `Headache`, `Bloating`, `Backache`, `Tender breasts`). Inactive chips use `{colors.surface-subtle}`; active chips tint with their category dot hue at soft opacity + `1dp` border.
- **Tier 3 — Freeform Journal Canvas**: Expandable `{colors.surface-subtle}` card (`{rounded.md}`) with distraction-free multi-line plain-text input (`16sp`, `1.5` line height, no formatting toolbar, no character limit).

### 6. Historical Import Summary Dialog
- **Surface**: Centered Material 3 dialog (`{rounded.lg}`, `{colors.surface-raised}`, `{spacing.5}` padding).
- **Content**: File name header, tabular summary counts (`Found 38 cycles, 142 notes across 2023–2026`), optional conflict notice if overlapping dates exist, and `[Cancel]` / `[Confirm Import]` (`{colors.period-confirmed}`) actions. Malformed files display `{colors.danger}` inline error with exact line number.

### 7. Preserved Nutrition Components `[Nutrition Tab]`
- **Macro Progress Header Card**: `{colors.surface-raised}` with `{rounded.md}` corners and `1dp` `{colors.border-hairline}` border; 4 gauges for Calories (`{colors.accent-primary}`), Protein, Carbs (`{colors.accent-highlight}`), and Fats using `tnum` figures.
- **Water Quick-Log Container Widget**: `{colors.water-surface}` card (`{rounded.md}`) with `+250ml` button in `{colors.water-primary}` and instant circular ring animation.
- **Food Search & Autocomplete Sheet**: Bottom sheet (`{rounded.lg}` top corners) in `{colors.surface-raised}` with full-width `{rounded.sm}` search bar, clear (`X`) button, two-line FTS5 results, and `"Custom"` chip tag.
- **Horizontal Week Navigation Strip**: 7-day pill row (`{rounded.xl}`) with `{colors.accent-primary}` selected pill and `{colors.ink-secondary}` unselected days.
- **Preserved Nutrition Sub-Surfaces**: `Meal Slot Cards`, `Nutrition FAB (+)`, `Log Food Quantity Modal`, and `Custom Food Editor Screen` inherit existing MyFoodTracker Material 3 layouts, `{colors.accent-primary}` actions, and `{rounded.sm}` / `{rounded.md}` / `{rounded.xl}` geometry verbatim.

### 8. Passcode Lock Screen *(Optional)*
- **Surface**: Full-screen `{colors.surface-base}` canvas with **Bottom Navigation Bar** and top app bar actions completely hidden.
- **PIN Indicator Dots**: Centered row of 4 circular `12dp` dots (`{rounded.full}`) — `{colors.border-hairline}` when empty, `{colors.period-confirmed}` when entered, and `{colors.danger}` with inline error label on mismatch.
- **Numeric Keypad**: 3x4 grid of `>= 48dp` circular `{colors.surface-raised}` (`{rounded.full}`) digit buttons (`0–9`) plus backspace, using `{colors.ink-primary}` `tnum` numerals.

### 9. Settings & Data Controls
- **Surface**: Scrollable `{colors.surface-base}` list of grouped `{colors.surface-raised}` preference cards (`{rounded.md}`, `1dp` `{colors.border-hairline}` border, `{spacing.4}` padding).
- **Controls**:
  - **Passcode Lock**: Material 3 switch (`{colors.period-confirmed}` active track) triggering Set/Confirm PIN or Verify PIN dialogs.
  - **Cycle Baseline Inputs**: Compact `{rounded.sm}` numeric text fields (`tnum`) for Cycle Length (`28d` default) and Period Duration (`5d` default).
  - **Anomaly Inclusion Toggles**: List rows for flagged `< 18d` or `> 60d` cycles with explicit M3 switches.
  - **Data Actions**: Full-width tonal/outlined action rows for `Import Historical Data`, `Backup / Restore Database` (restore confirmation styled with `{colors.danger}`), and preserved Nutrition Goals & CSV Export.

## Do's and Don'ts

| Do | Don't |
|---|---|
| Use soft warm undertones (`#FAF8F5` / `#161412`) for calm readability | Use harsh pure-white/black sterile contrast or neon accents |
| Distinguish confirmed periods (solid crimson) from predictions (30% pastel + dashed border) | Render predicted cycles with solid fills that look like logged history |
| Cap Category Status Dots at 3 per calendar cell | Overflow cells with 4+ dots, text previews, or streak badges |
| Keep Nutrition Bio-Green (`#1B4D3E`) and Water Blue (`#0288D1`) isolated to the Nutrition tab | Mix Nutrition's emerald/blue palette into the Calendar/Notes journaling UI |
| Use tabular monospace figures (`tnum`) for macro readouts and cycle day counts | Use proportional numerals that shift horizontally on state updates |
| Provide instant local feedback (`<100ms`) with tonal elevation and `1dp` hairlines | Show loading spinners for local Room DB operations or heavy drop shadows |
