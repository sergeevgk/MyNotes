# Glossary — MyNotes (MyFoodTracker)

- **Calendar Grid:** The default monthly view displaying date cells, active/predicted period pill bars, and categorized status dots.
- **Daily Entry Sheet:** The unified modal bottom sheet for a single calendar date containing period flow controls, structured check-in chips, and a freeform journal note.
- **Period Span:** A continuous sequence of days logged as active menstruation (gap `<= 1` day), defined by start date, end date, duration, and flow records.
- **Past Confirmed Period:** A recorded period span rendered as a solid, high-contrast pill bar (deep rose / crimson).
- **Future Predicted Cycle:** A mathematical projection of the next cycle start and duration, rendered as a dashed or 30% opacity pastel pill bar.
- **Category Status Dot:** A compact circular indicator beneath a date numeral (max 3 per cell; priority `Symptoms > Mood > Wellness > Freeform-only`):
  - **Green:** Wellness, energy, sleep, or activity.
  - **Purple/Blue:** Mood or emotional check-in.
  - **Amber/Orange:** Physical symptoms (e.g., cramps, headache, bloating).
  - **Neutral:** Freeform text only without chips.
- **Check-in Chip:** A single-tap selectable attribute for rapid daily self-assessment (e.g., `Pleasant`, `Cramps`, `Well-rested`).
- **Freeform Journal Note:** An unconstrained plain-text canvas within the Daily Entry Sheet for personal writing.
- **Rolling Average Window:** The dynamic calculation window evaluating the user's last 3 to 6 completed valid cycles to estimate cycle length and duration.
- **Anomaly Cycle:** A cycle shorter than 18 days or longer than 60 days, excluded from rolling average calculations unless manually verified by the user.
- **Nutrition Module:** The isolated secondary top-level tab housing the existing Food Tracker (macros, meals, recipes, FTS5 food catalog, water tracking).
