package com.example.myfoodtracker.di

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.example.myfoodtracker.data.db.AppDatabase
import com.example.myfoodtracker.data.db.AppDatabaseMigrations
import com.example.myfoodtracker.data.db.CatalogMigrations
import com.example.myfoodtracker.data.db.FoodCatalogDatabase
import com.example.myfoodtracker.data.backup.DatabaseBackupManager
import com.example.myfoodtracker.data.repository.DailyEntryRepositoryImpl
import com.example.myfoodtracker.data.repository.FoodCatalogRepositoryImpl
import com.example.myfoodtracker.data.repository.MealRepositoryImpl
import com.example.myfoodtracker.data.repository.PeriodRepositoryImpl
import com.example.myfoodtracker.data.repository.SessionRepositoryImpl
import com.example.myfoodtracker.data.repository.UserRepositoryImpl
import com.example.myfoodtracker.data.export.HistoricalImportFileReader
import com.example.myfoodtracker.data.export.HistoricalImportParser
import com.example.myfoodtracker.data.export.LogExportFileWriter
import com.example.myfoodtracker.domain.repository.DailyEntryRepository
import com.example.myfoodtracker.domain.repository.FoodCatalogRepository
import com.example.myfoodtracker.domain.repository.HistoricalDataParser
import com.example.myfoodtracker.data.repository.RecipeRepositoryImpl
import com.example.myfoodtracker.domain.repository.MealRepository
import com.example.myfoodtracker.domain.repository.PeriodRepository
import com.example.myfoodtracker.domain.repository.RecipeRepository
import com.example.myfoodtracker.domain.repository.SessionRepository
import com.example.myfoodtracker.domain.repository.UserRepository
import com.example.myfoodtracker.domain.repository.WaterRepository
import com.example.myfoodtracker.data.repository.WaterRepositoryImpl
import com.example.myfoodtracker.domain.usecase.AddMealEntryUseCase
import com.example.myfoodtracker.domain.usecase.AuthenticateUserUseCase
import com.example.myfoodtracker.domain.usecase.BackupDatabaseUseCase
import com.example.myfoodtracker.domain.usecase.CreateProfileUseCase
import com.example.myfoodtracker.domain.usecase.DeleteMealEntryUseCase
import com.example.myfoodtracker.domain.usecase.DisablePasscodeLockUseCase
import com.example.myfoodtracker.domain.usecase.EnablePasscodeLockUseCase
import com.example.myfoodtracker.domain.usecase.EnsureImplicitLocalProfileUseCase
import com.example.myfoodtracker.domain.usecase.ExportLogsUseCase
import com.example.myfoodtracker.domain.usecase.GetCalendarMonthUseCase
import com.example.myfoodtracker.domain.usecase.PredictCyclesUseCase
import com.example.myfoodtracker.domain.usecase.PruneStaleAnomalyOverridesUseCase
import com.example.myfoodtracker.domain.usecase.CommitHistoricalImportUseCase
import com.example.myfoodtracker.domain.usecase.PreviewHistoricalImportUseCase
import com.example.myfoodtracker.domain.usecase.GetDailyRecordUseCase
import com.example.myfoodtracker.domain.usecase.GetMealEntriesByDateUseCase
import com.example.myfoodtracker.domain.usecase.GetMealEntriesUseCase
import com.example.myfoodtracker.domain.usecase.GetWaterTotalUseCase
import com.example.myfoodtracker.domain.usecase.HasCalendarHistoryUseCase
import com.example.myfoodtracker.domain.usecase.LogFoodEntryUseCase
import com.example.myfoodtracker.domain.usecase.LogRecipeUseCase
import com.example.myfoodtracker.domain.usecase.LogQuickAddUseCase
import com.example.myfoodtracker.domain.usecase.LogWaterUseCase
import com.example.myfoodtracker.domain.usecase.LogoutUseCase
import com.example.myfoodtracker.domain.usecase.CreateCustomFoodUseCase
import com.example.myfoodtracker.domain.usecase.SearchFoodUseCase
import com.example.myfoodtracker.domain.usecase.RestoreMealEntryUseCase
import com.example.myfoodtracker.domain.usecase.DeleteRecipeUseCase
import com.example.myfoodtracker.domain.usecase.GetRecipesUseCase
import com.example.myfoodtracker.domain.usecase.RestoreRememberedSessionUseCase
import com.example.myfoodtracker.domain.usecase.SaveDailyRecordUseCase
import com.example.myfoodtracker.domain.usecase.SaveRecipeUseCase
import com.example.myfoodtracker.domain.usecase.UpdateMealEntryUseCase
import com.example.myfoodtracker.presentation.MealViewModel
import com.example.myfoodtracker.presentation.viewmodel.CalendarViewModel
import com.example.myfoodtracker.presentation.viewmodel.DailyEntryViewModel
import com.example.myfoodtracker.presentation.viewmodel.DashboardViewModel
import com.example.myfoodtracker.presentation.viewmodel.FoodSearchViewModel
import com.example.myfoodtracker.presentation.viewmodel.PasscodeAuthViewModel
import com.example.myfoodtracker.presentation.viewmodel.ProfileSetupViewModel
import com.example.myfoodtracker.presentation.viewmodel.RecipeBuilderViewModel
import com.example.myfoodtracker.presentation.viewmodel.RecipeViewModel
import com.example.myfoodtracker.presentation.viewmodel.SettingsViewModel
import android.content.Context
import com.example.myfoodtracker.data.local.SharedPrefsPasscodeLockStore
import com.example.myfoodtracker.data.local.SharedPrefsCyclePreferencesStore
import com.example.myfoodtracker.data.local.SharedPrefsSessionStorage
import com.example.myfoodtracker.data.local.SharedPrefsPasscodeAttemptTracker
import com.example.myfoodtracker.domain.repository.PasscodeAttemptStore
import com.example.myfoodtracker.domain.repository.CyclePreferencesStore
import com.example.myfoodtracker.domain.repository.PasscodeLockStore
import com.example.myfoodtracker.domain.repository.SessionStorage
import com.example.myfoodtracker.presentation.navigation.WarmResumeLockGate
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

    // Passcode attempt tracking (lockout, story 7.1) — same SharedPreferences
    // singleton as the session storage; no Room table, no schema bump.
    single<PasscodeAttemptStore> { SharedPrefsPasscodeAttemptTracker(get()) }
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
    factory { GetMealEntriesUseCase(get()) }
    factory { GetMealEntriesByDateUseCase(get()) }
    factory { AddMealEntryUseCase(get()) }
    factory { UpdateMealEntryUseCase(get()) }
    factory { DeleteMealEntryUseCase(get()) }
    factory { CreateProfileUseCase(get()) }
    factory { AuthenticateUserUseCase(get(), get(), get()) }
    factory { LogoutUseCase(get()) }
    factory { RestoreRememberedSessionUseCase(get()) }
    factory { EnsureImplicitLocalProfileUseCase(get(), get()) }
    factory { EnablePasscodeLockUseCase(get(), get(), get()) }
    factory { DisablePasscodeLockUseCase(get(), get(), get()) }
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

    // Infrastructure
    single { LogExportFileWriter(androidContext()) }
    single { HistoricalImportFileReader(androidContext()) }
    single<HistoricalDataParser> { HistoricalImportParser() }
    single { DatabaseBackupManager(androidContext(), get(), get()) }

    // ViewModels
    viewModel { CalendarViewModel(get(), get()) }
    viewModel { DailyEntryViewModel(get(), get()) }
    viewModel { MealViewModel(get(), get(), get(), get()) }
    viewModel { ProfileSetupViewModel(get()) }
    viewModel { PasscodeAuthViewModel(get(), get(), get(), get(), get()) }
    viewModel { DashboardViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    viewModel { RecipeViewModel(get(), get(), get(), get()) }
    viewModel { RecipeBuilderViewModel(get()) }
    viewModel { FoodSearchViewModel(get(), get(), get()) }
    viewModel {
        SettingsViewModel(
            get(), get(), get(), get(), get(), get(), get(), get(), get(),
            get(), get()
        )
    }
}
