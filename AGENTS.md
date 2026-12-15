# Agent instructions

## WSL builds (opencode runs in Ubuntu WSL, Android Studio runs on Windows)

- `local.properties` is gitignored and rewritten by Windows Studio on every open
  with `sdk.dir=C\:\\Users\\Xenae\\AppData\\Local\\Android\\Sdk`. Never commit it.
- On Linux that Windows path does not exist, so AGP prints
  `WARNING: ... sdk.dir property in local.properties file. Problem: Directory does not exist`
  and falls back to `$ANDROID_HOME`. That warning is harmless — do not "fix" the file permanently.

### 1. Check the environment before any Gradle call

```sh
echo "JAVA_HOME=$JAVA_HOME ANDROID_HOME=$ANDROID_HOME"
which java; java -version 2>&1 | head -n 2
```

Expect: `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64`,
`java 21.0.x Ubuntu`, `ANDROID_HOME=$HOME/Android/Sdk`.
(`java` must be Linux; Windows JBR is only `winjava` via `$WIN_JBR_HOME`,
Windows SDK is only `$WIN_ANDROID_HOME`.)

### 2. Run Gradle normally (no flag exists to override `sdk.dir`)

`-Psdk.dir=...` and `-Pandroid.sdk.dir=...` do NOT override `local.properties`
(verified). Just run, e.g.:

```sh
./gradlew :app:assembleDebug
```

### 3. If the build fails with an SDK error, temp-swap the file for one command only

Only needed if `local.properties` contains a *valid* Linux path pointing at the
wrong SDK, or `ANDROID_HOME` is unset (symptom: `missing AAPT`,
`Build Tools ... is corrupted`). Procedure:

```sh
cp local.properties /tmp/local.properties.bak
sed -i "s|^sdk.dir=.*|sdk.dir=$HOME/Android/Sdk|" local.properties
./gradlew :app:assembleDebug
mv /tmp/local.properties.bak local.properties
```

Always restore the backup immediately; never leave the swap in place and never
commit `local.properties`.

## Testing and Emulator Policy

- **No running Android emulator**: Do NOT launch or run the Android emulator for automated or interactive testing (neither directly via `emulator` / `emulator.exe` nor via `android emulator` CLI). There are known difficulties with it for now.
- **Explicit manual testing notice**: Every time manual testing or on-device verification is needed (such as instrumented tests like `connectedDebugAndroidTest`, UI walk-throughs, or hardware/device-specific checks), do NOT attempt to run the emulator. Instead, mention this explicitly in the results and deliverables so the developer can perform manual testing.
- **Automated verification standard**: Rely on JVM unit tests (`./gradlew testDebugUnitTest` or `.\gradlew.bat testDebugUnitTest`), compile checks (`compileDebugSources`), and build assembly (`:app:assembleDebug`, `:app:assembleDebugAndroidTest`).


<!-- bmad:context -->
<!-- Verified 2026-12-09 against 490f3bf. Managed by bmad-project-context; edits inside this block are replaced on refresh. Keep anything you want preserved outside the markers. -->

## MyNotes

Offline-first Android personal journaling, period-tracking, and nutrition app (Kotlin, Material 3 Views + View Binding, Room 3, Koin). Planning, specs, and tickets live in `_bmad-output/initiative-mynotes/` (active initiative: `initiative-mynotes`).

## Policy

- Keep all user data strictly local in Room; never add network calls, ad SDKs, analytics, or telemetry.
- Never re-add `.fallbackToDestructiveMigration()` in `AppModule.kt`; write an explicit Room `Migration` in `AppDatabaseMigrations.ALL` and keep `exportSchema = true`.
- Lock the app to portrait orientation; never add rotation/config-change state-survival ceremony (`onSaveInstanceState` draft bundles, `isChangingConfigurations` rotation guards, or ViewModel wrappers created solely for rotation).
- TalkBack support is frozen: never add new custom accessibility formatters, dynamic TalkBack prose, or `announceForAccessibility` calls; keep only static `contentDescription` on icon-only buttons where Android Lint requires it.
- Use AndroidX `BiometricPrompt` (`BIOMETRIC_WEAK | DEVICE_CREDENTIAL`) configurable in Settings (immediate `BiometricPrompt` confirmation on `ON -> OFF`) for App Lock — never add custom PIN keypads, PBKDF2/KDF hashing, or custom lockout trackers.

## Where things are

- DI root: `app/src/main/java/com/example/mynotes/di/AppModule.kt` — register all Koin `single`, `factory`, and `viewModel` bindings here; never scatter modules.
- Main DB: `app/src/main/java/com/example/mynotes/data/db/AppDatabase.kt` (v5) and `BackupDatabaseUseCase.kt` — any schema version bump must update `EXPECTED_USER_VERSION` and `REQUIRED_TABLES` in lockstep.
- Architecture & UX contracts: `_bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md` and `_bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/` (`DESIGN.md`, `EXPERIENCE.md`).

## Conventions that differ from defaults

- Keep `domain/` pure Kotlin with zero Android or Room imports; map Room entities to domain models via private mappers inside `data/` repositories and never leak entities or `data/` IO classes into `domain/` or `presentation/`.
- Write single-purpose UseCases as Koin `factory` classes with `operator fun invoke()` only for non-trivial business logic, domain math, or multi-repository orchestration; inject `domain/repository/*` interfaces directly into ViewModels for trivial single-call reads/writes instead of 1-line pass-through UseCases.
- Keep local Room DAO reads/writes synchronous (`.allowMainThreadQueries()`); offload CPU/IO-heavy work (PBKDF2 passcode hashing, CSV/JSON import) to `Dispatchers.Default` / `Dispatchers.IO`.
- Keep all SQL inside DAO interfaces, enforce `ForeignKey.CASCADE` + indexed FK columns on child entities, and let SQLite handle cascade deletes.
- Keep Room repository writes returning `Unit` instead of running discarded post-write `SELECT`s; use targeted SQL queries (by ID, date range, or `GROUP BY`) instead of whole-table Kotlin scans.
- In Fragments, nullify `_binding = null` in `onDestroyView()` and observe `LiveData` with `viewLifecycleOwner`; never hold Android `Context` or Views in ViewModels (pass string resource IDs).
- Use `activity_`, `fragment_`, `item_` prefixes and `snake_case` view IDs in XML layouts.
- Mock repository interfaces in JVM unit tests (`testDebugUnitTest`); run DAO integration tests in `androidTest` with `Room.inMemoryDatabaseBuilder` closed in `tearDown()`.

## Known pitfalls

- Keep `BundledSQLiteDriver()` on `FoodCatalogDatabase` in `AppModule.kt` — platform SQLite lacks FTS5 and breaks food search.
- Room 3 `@Relation` requires plural `parentColumns`/`entityColumns` arrays plus explicit `entity = X::class`.
- Do not add double-tap or in-flight guards on synchronous Room actions or idempotent writes; reserve them strictly for slow, non-idempotent background IO (e.g., historical CSV/JSON merge import).
- Validate user input at one boundary only — never re-validate values already constrained by XML controls (`inputType`, `maxLength`, fixed dropdowns/chips, `MaterialDatePicker`) or re-validate DB-persisted rows across ViewModels, UseCases, and Repositories.
- Do not write unit tests for 1-line pass-through UseCases, literal constants, or trivial `LiveData` getter/setter echoes; test business logic once at its owning layer.

<!-- /bmad:context -->
