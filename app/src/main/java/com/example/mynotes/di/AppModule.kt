package com.example.mynotes.di

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.example.mynotes.data.db.AppDatabase
import com.example.mynotes.data.db.AppDatabaseMigrations
import com.example.mynotes.data.db.CatalogMigrations
import com.example.mynotes.data.db.FoodCatalogDatabase
import com.example.mynotes.data.backup.DatabaseBackupManager
import com.example.mynotes.data.repository.DailyEntryRepositoryImpl
import com.example.mynotes.data.repository.FoodCatalogRepositoryImpl
import com.example.mynotes.data.repository.MealRepositoryImpl
import com.example.mynotes.data.repository.PeriodRepositoryImpl
import com.example.mynotes.data.repository.SessionRepositoryImpl
import com.example.mynotes.data.repository.UserRepositoryImpl
import com.example.mynotes.data.export.HistoricalImportFileReader
import com.example.mynotes.data.export.HistoricalImportParser
import com.example.mynotes.data.export.LogExportFileWriter
import com.example.mynotes.domain.repository.DailyEntryRepository
import com.example.mynotes.domain.repository.FoodCatalogRepository
import com.example.mynotes.domain.repository.HistoricalDataParser
import com.example.mynotes.data.repository.RecipeRepositoryImpl
import com.example.mynotes.domain.repository.MealRepository
import com.example.mynotes.domain.repository.PeriodRepository
import com.example.mynotes.domain.repository.RecipeRepository
import com.example.mynotes.domain.repository.SessionRepository
import com.example.mynotes.domain.repository.UserRepository
import com.example.mynotes.domain.repository.WaterRepository
import com.example.mynotes.data.repository.WaterRepositoryImpl
import com.example.mynotes.domain.usecase.BackupDatabaseUseCase
import com.example.mynotes.domain.usecase.DeleteMealEntryUseCase
import com.example.mynotes.domain.usecase.EnsureImplicitLocalProfileUseCase
import com.example.mynotes.domain.usecase.ExportLogsUseCase
import com.example.mynotes.domain.usecase.GetCalendarMonthUseCase
import com.example.mynotes.domain.usecase.PredictCyclesUseCase
import com.example.mynotes.domain.usecase.PruneStaleAnomalyOverridesUseCase
import com.example.mynotes.domain.usecase.CommitHistoricalImportUseCase
import com.example.mynotes.domain.usecase.PreviewHistoricalImportUseCase
import com.example.mynotes.domain.usecase.GetDailyRecordUseCase
import com.example.mynotes.domain.usecase.GetMealEntriesByDateUseCase
import com.example.mynotes.domain.usecase.GetWaterTotalUseCase
import com.example.mynotes.domain.usecase.HasCalendarHistoryUseCase
import com.example.mynotes.domain.usecase.LogFoodEntryUseCase
import com.example.mynotes.domain.usecase.LogRecipeUseCase
import com.example.mynotes.domain.usecase.LogQuickAddUseCase
import com.example.mynotes.domain.usecase.LogWaterUseCase
import com.example.mynotes.domain.usecase.LogoutUseCase
import com.example.mynotes.domain.usecase.CreateCustomFoodUseCase
import com.example.mynotes.domain.usecase.SearchFoodUseCase
import com.example.mynotes.domain.usecase.RestoreMealEntryUseCase
import com.example.mynotes.domain.usecase.DeleteRecipeUseCase
import com.example.mynotes.domain.usecase.GetRecipesUseCase
import com.example.mynotes.domain.usecase.SaveDailyRecordUseCase
import com.example.mynotes.domain.usecase.SaveRecipeUseCase
import com.example.mynotes.presentation.viewmodel.CalendarViewModel
import com.example.mynotes.presentation.viewmodel.DataPortabilityViewModel
import com.example.mynotes.presentation.viewmodel.DailyEntryViewModel
import com.example.mynotes.presentation.viewmodel.DashboardViewModel
import com.example.mynotes.presentation.viewmodel.FoodSearchViewModel
import com.example.mynotes.presentation.viewmodel.PasscodeAuthViewModel
import com.example.mynotes.presentation.viewmodel.RecipeBuilderViewModel
import com.example.mynotes.presentation.viewmodel.RecipeViewModel
import com.example.mynotes.presentation.viewmodel.SettingsViewModel
import android.content.Context
import com.example.mynotes.data.local.SharedPrefsPasscodeLockStore
import com.example.mynotes.data.local.SharedPrefsCyclePreferencesStore
import com.example.mynotes.data.local.SharedPrefsSessionStorage
import com.example.mynotes.domain.repository.CyclePreferencesStore
import com.example.mynotes.domain.repository.DatabaseBackupPort
import com.example.mynotes.domain.repository.HistoricalImportPort
import com.example.mynotes.domain.repository.LogExportPort
import com.example.mynotes.domain.repository.PasscodeLockStore
import com.example.mynotes.domain.repository.SessionStorage
import com.example.mynotes.presentation.navigation.WarmResumeLockGate
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    // Database
    single {
        Room.databaseBuilder(
            get(),
            AppDatabase::class.java,
            "meals_database"
        )
        .addMigrations(*AppDatabaseMigrations.ALL)
        .allowMainThreadQueries()
        .build()
    }
    single { get<AppDatabase>().mealDao() }
    single { get<AppDatabase>().recipeDao() }
    single { get<AppDatabase>().userProfileDao() }
    single { get<AppDatabase>().waterLogDao() }
    single { get<AppDatabase>().dailyEntryDao() }
    single { get<AppDatabase>().periodLogDao() }

    // Food catalog database — FTS5 requires the bundled SQLite driver
    //
    // Catalog schema is seeded from a bundled asset and extended by user data
    // (`is_custom = 1` rows in `catalog_foods`). A destructive fallback would
    // re-copy or blank the asset on a version bump and kill those custom foods.
    // A future version bump MUST ship an explicit `Migration` in
    // `CatalogMigrations.ALL` — `CatalogCustomFoodPreserver` does the
    // preservation work there (story 6.3 / deferred-work 3.1-F1).
    //
    // The main database builder above also uses explicit non-destructive
    // migrations via `AppDatabaseMigrations.ALL` (AD-9).
    single {
        Room.databaseBuilder(get(), FoodCatalogDatabase::class.java, "food_catalog")
            .setDriver(BundledSQLiteDriver())
            .createFromAsset("databases/food_catalog.db")
            .addMigrations(*CatalogMigrations.ALL)
            .allowMainThreadQueries()
            .build()
    }
    single { get<FoodCatalogDatabase>().foodCatalogDao() }
    single<FoodCatalogRepository> { FoodCatalogRepositoryImpl(get()) }
    factory { SearchFoodUseCase(get(), get()) }
    factory { CreateCustomFoodUseCase(get()) }

    // Session Preferences & Storage
    single {
        androidContext().getSharedPreferences(
            SharedPrefsSessionStorage.PREFS_NAME,
            Context.MODE_PRIVATE
        )
    }
    single<SessionStorage> { SharedPrefsSessionStorage(get()) }
    single<PasscodeLockStore> { SharedPrefsPasscodeLockStore(get()) }
    single { WarmResumeLockGate() }

    // Repositories
    single<SessionRepository> { SessionRepositoryImpl(get()) }
    single<MealRepository> { MealRepositoryImpl(get(), get()) }
    single<RecipeRepository> { RecipeRepositoryImpl(get(), get()) }
    single<UserRepository> { UserRepositoryImpl(get()) }
    single<WaterRepository> { WaterRepositoryImpl(get(), get()) }
    single<PeriodRepository> { PeriodRepositoryImpl(get()) }
    single<DailyEntryRepository> { DailyEntryRepositoryImpl(get()) }
    single<CyclePreferencesStore> { SharedPrefsCyclePreferencesStore(get()) }

    // Use Cases
    factory { GetMealEntriesByDateUseCase(get()) }
    factory { DeleteMealEntryUseCase(get()) }
    factory { LogoutUseCase(get()) }
    factory { EnsureImplicitLocalProfileUseCase(get(), get()) }
    factory { LogWaterUseCase(get()) }
    factory { GetWaterTotalUseCase(get()) }
    factory { LogQuickAddUseCase(get()) }
    factory { SaveRecipeUseCase(get()) }
    factory { GetRecipesUseCase(get()) }
    factory { DeleteRecipeUseCase(get()) }
    factory { LogFoodEntryUseCase(get()) }
    factory { RestoreMealEntryUseCase(get()) }
    factory { LogRecipeUseCase(get(), get()) }
    factory { ExportLogsUseCase(get(), get()) }
    factory { BackupDatabaseUseCase() }
    factory { GetCalendarMonthUseCase(get(), get(), get()) }
    factory { PredictCyclesUseCase(get(), get()) }
    factory { PruneStaleAnomalyOverridesUseCase(get(), get()) }
    factory { PreviewHistoricalImportUseCase(get(), get(), get(), get()) }
    factory { CommitHistoricalImportUseCase(get(), get()) }
    factory { GetDailyRecordUseCase(get(), get()) }
    factory { SaveDailyRecordUseCase(get()) }
    factory { HasCalendarHistoryUseCase(get(), get()) }

    // Infrastructure — data-portability IO adapters behind their domain ports (AD-1)
    single<HistoricalDataParser> { HistoricalImportParser() }
    single<DatabaseBackupPort> { DatabaseBackupManager(androidContext(), get(), get()) }
    single<HistoricalImportPort> { HistoricalImportFileReader() }
    single<LogExportPort> { LogExportFileWriter(androidContext()) }

    // ViewModels
    viewModel { CalendarViewModel(get(), get()) }
    viewModel { DailyEntryViewModel(get(), get()) }
    viewModel { PasscodeAuthViewModel(get(), get(), get()) }
    viewModel { DashboardViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    viewModel { RecipeViewModel(get(), get(), get()) }
    viewModel { RecipeBuilderViewModel(get()) }
    viewModel { FoodSearchViewModel(get(), get(), get()) }
    viewModel {
        SettingsViewModel(
            get(), get(), get(), get(), get()
        )
    }
    viewModel {
        DataPortabilityViewModel(
            get(), get(), get(), get(), get(), get(), get(), get()
        )
    }
}
