# Technical Addendum: MyNotes

This document contains technical implementation notes, database schema definitions, and migration guidelines decoupled from [prd.md](prd.md).

---

## 1. Data Models & Room Schema Extensions

### 1.1 New Room Database Entities

```kotlin
// Room Entity: Daily well-being and journal entry
@Entity(tableName = "daily_entries")
data class DailyEntryEntity(
    @PrimaryKey val date: String, // ISO-8601 YYYY-MM-DD
    val mood: String?, // pleasant | neutral | unpleasant
    val energyLevel: String?, // high | moderate | low | exhausted
    val sleepQuality: String?, // well_rested | average | poor
    val symptoms: List<String>, // cramps, headache, bloating, etc. (TypeConverter JSON/CSV)
    val freeformNote: String?,
    val updatedAt: Long = System.currentTimeMillis()
)

// Room Entity: Period active status per day
@Entity(
    tableName = "period_logs",
    indices = [Index(value = ["date"], unique = true)]
)
data class PeriodLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String, // ISO-8601 YYYY-MM-DD
    val flowIntensity: String, // SPOTTING, LIGHT, MEDIUM, HEAVY
    val isConfirmed: Boolean = true
)

// In-Memory or Computed Model: Multi-Day Period Span
data class PeriodSpan(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val durationDays: Int,
    val averageFlow: String,
    val isProjected: Boolean = false
)
```

### 1.2 Database Migration Strategy
- Current Room database version: 1 (or current active version in `AppDatabase.kt`).
- Migration steps:
  1. Add `daily_entries` and `period_logs` tables.
  2. Preserve existing `meals`, `food_items`, `recipes`, `water_logs`, and profile entities without disruption.
  3. Keep `BundledSQLiteDriver` for the catalog database and framework driver for the primary database as specified in `project-context.md`.

---

## 2. Cycle Prediction Math & Anomaly Algorithm

### 2.1 Cycle Duration Calculation
- **Cycle Start**: First day of a contiguous sequence of active period days.
- **Contiguity Rule**: A period span is considered contiguous if consecutive logged days have no gap > 1 day.
- **Cycle Length**: Number of days from `PeriodStart[i]` to `PeriodStart[i+1]`.

### 2.2 Rolling Average Calculation
- **Window Size**: Last $N$ cycles, where $N = \min(\text{available valid cycles}, 6)$.
- **Minimum History**: Requires $\ge 3$ completed cycles for adaptive calculation. Prior to 3 cycles, use user-configured baseline (default: 28 days cycle, 5 days duration).
- **Anomaly Filter**: If `CycleLength < 18` or `CycleLength > 60`, exclude from rolling average unless user explicitly flags cycle as verified.
- **Next Predicted Start Date**:
  $$\text{PredictedStart} = \text{LastPeriodStart} + \text{round}\left(\frac{1}{N}\sum_{i=1}^N \text{CycleLength}_i\right)$$
- **Predicted Duration**:
  $$\text{PredictedDuration} = \text{round}\left(\frac{1}{N}\sum_{i=1}^N \text{BleedingDuration}_i\right)$$

---

## 3. Historical Data Import Specification

### 3.1 Fallback Flat CSV Format
A standard UTF-8 CSV file structured as follows:

```csv
date,record_type,flow_intensity,symptoms,note
2023-01-15,period_start,MEDIUM,cramps,Started during morning
2023-01-16,period_ongoing,HEAVY,cramps;headache,
2023-01-17,period_ongoing,MEDIUM,,
2023-01-18,period_ongoing,LIGHT,,
2023-01-19,period_end,SPOTTING,,Felt better by evening
2023-01-28,note,,,Went for a long walk feeling great
```

### 3.2 JSON Alternative Format
```json
[
  {
    "date": "2023-01-15",
    "period": { "active": true, "flow": "MEDIUM" },
    "symptoms": ["cramps"],
    "note": "Started during morning"
  },
  {
    "date": "2023-01-28",
    "mood": "pleasant",
    "note": "Went for a long walk feeling great"
  }
]
```

### 3.3 Import Processor Invariants
- Atomicity: All rows in the import file are validated before writing. If any date is malformed, the import aborts with a descriptive error line number.
- Non-Destructive Merge: Existing dates with notes are either merged or prompted for overwrite confirmation.
