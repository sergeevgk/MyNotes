---
id: 3
type: story
title: "Localize recentFoods Ranking and Collapse Nutrition Pass-Through UseCases"
parent: epic-architecture-deepening-and-settings-io-ports
covers: [E08-REQ-07, E08-REQ-08]
okrs: []
invariants: [INV-1, INV-2, INV-3, INV-5]
context:
  - _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
  - AGENTS.md
  - app/src/main/java/com/example/mynotes/presentation/viewmodel/DashboardViewModel.kt
  - app/src/main/java/com/example/mynotes/presentation/viewmodel/FoodSearchViewModel.kt
  - app/src/main/java/com/example/mynotes/domain/usecase/SearchFoodUseCase.kt
after: [2]
refined: true
hitl: false
risk: low
---

# Localize recentFoods Ranking and Collapse Nutrition Pass-Through UseCases

## Description

Move `recentFoods()` meal scanning, deduplication, and per-100g macro rescaling out of `FoodSearchViewModel` into `SearchFoodUseCase` (backed by a targeted query or repository method), and delete the 8 single-line pass-through UseCases (`DeleteMealEntryUseCase`, `GetMealEntriesByDateUseCase`, `RestoreMealEntryUseCase`, `GetWaterTotalUseCase`, `LogWaterUseCase`, `GetRecipesUseCase`, `DeleteRecipeUseCase`, `LogoutUseCase`) so ViewModels cross `domain/repository/*` interfaces directly per amended `AD-1`/`AD-4`.

## Requirements

- **E08-REQ-07 — Localize `recentFoods()` Out of `FoodSearchViewModel`:** `FoodSearchViewModel` shall no longer inject `MealRepository` or run a whole-table meal scan; recent-food retrieval and macro scaling shall live inside `SearchFoodUseCase` (backed by a targeted query or repository method).
- **E08-REQ-08 — Remove 1-Line Pass-Through UseCases:** `DeleteMealEntryUseCase`, `GetMealEntriesByDateUseCase`, `RestoreMealEntryUseCase`, `GetWaterTotalUseCase`, `LogWaterUseCase`, `GetRecipesUseCase`, `DeleteRecipeUseCase`, and `LogoutUseCase` shall be removed, with ViewModels crossing `domain/repository/*` interfaces directly per amended `AD-1`/`AD-4` and `AppModule.kt` cleaned up.

## Invariants & Boundaries

- Binding invariants: `INV-1` (Room v5 Schema Compatibility), `INV-2` (Pure Kotlin Domain & Port Seams), `INV-3` (Dual-Domain Isolation / `R14` Nutrition regression protection), `INV-5` (No Automated Emulator Runs).
- Must not change: FTS5 search behavior/latency (`AD-8`), `LogFoodEntryUseCase`, `LogQuickAddUseCase`, `LogRecipeUseCase`, `CreateCustomFoodUseCase`, `SaveRecipeUseCase`, or any Nutrition UI behavior.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E08-REQ-07 | Query recent foods via `SearchFoodUseCase` / `FoodSearchViewModel` | `FoodSearchViewModel` has no `MealRepository` dependency; recent foods return deduplicated per-100g scaled items | JVM unit test (`SearchFoodUseCaseTest`, `FoodSearchViewModelTest`) |
| E08-REQ-08 | Build and run Nutrition ViewModel tests | All 8 pass-through UseCase files and Koin bindings removed; `DashboardViewModel`, `RecipeViewModel`, and `SettingsViewModel` pass all tests | `./gradlew testDebugUnitTest :app:assembleDebug` |

Verify: `./gradlew testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` passes with zero Nutrition regression (`R14`).

## References

- parent — _bmad-output/initiative-mynotes/tickets/epic-architecture-deepening-and-settings-io-ports/epic-architecture-deepening-and-settings-io-ports.md, section Requirements
- architecture — _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md, section Invariants & Rules
- agents — AGENTS.md, section Conventions that differ from defaults
