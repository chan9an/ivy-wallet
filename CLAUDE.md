# CLAUDE.md

## Project overview
Personal finance Android app ("Neo Ledger"), derived from an open-source GPL v3 codebase (internal package names keep the old `com.ivy.*` namespace on purpose).
Kotlin 2.0.20, Jetpack Compose, Room 2.6.1 (DB version 130), Hilt 2.52, MVI/UDF with Compose-runtime ViewModels, ArrowKt, Coroutines/Flow.
Multi-module Gradle (Kotlin DSL, version catalog `gradle/libs.versions.toml`): `app`, `feature/*`, `shared/*`, `widget/*`, `temp/*` (legacy).
minSdk 28, targetSdk/compileSdk 36. See `ARCHITECTURE.md` for modules, schema, and import/export details.

## Commands (run from repo root; wrapper is `./gradlew`)
- Build debug APK: `./gradlew :app:assembleDebug`
- Unit tests (all modules): `./gradlew testDebugUnitTest` (also `scripts/unitTests.sh`)
- Unit tests, one module: `./gradlew :shared:data:core:testDebugUnitTest`
- Instrumented DB/backup tests (needs device/emulator): `./gradlew :shared:data:core:connectedDebugAndroidTest` and `:shared:domain:connectedDebugAndroidTest`
- Static analysis: `./gradlew detekt` (auto-format: `./gradlew detektFormat`)
- Android lint: `./gradlew lintR` (baseline: `app/lint-baseline.xml`)
- Screenshot tests: `scripts/paparazziScreenshotTests.sh`
- Module graph check: `com.jraska.module.graph.assertion` plugin; regenerate graph with `scripts/generateModulesGraph.sh`
- Build variants: `debug`, `demo`, `release` (UNKNOWN: whether a local release build needs signing secrets).

## Strict rules
1. **Read `ARCHITECTURE.md` before touching Room entities, DAOs, migrations, backup, or import/export code.** Update it in the same change if facts change.
2. **Preserve local data compatibility.**
   - Never rename/remove entity fields, tables, or `@SerialName` keys; backups (`IvyWalletCompleteData`) and old DBs depend on them.
   - Any schema change requires bumping `IvyRoomDatabase` version, adding a `Migration<N>to<N+1>_*` in `shared/data/core/.../db/migration/`, registering it in `migrations()`, and committing the exported schema JSON in `shared/data/core/schemas/`.
   - New serialized fields need defaults so old backups still import. Keep the deprecated `isSynced`/`isDeleted`/`lastSyncTime` fields.
   - Keep the backup format (zip containing one UTF‑16 `.json`) and the CSV export header unchanged unless explicitly asked.
3. **Do not add external cloud/network API dependencies** (no new Ktor/Retrofit/Firebase/analytics/sync/auth SDKs or endpoints). The data stays on-device. Existing network-related deps are legacy; do not extend them.
4. Do not run destructive operations on user data or the DB (clear data, uninstall, `fallbackToDestructiveMigration`).

## Conventions
- Follow `docs/Guidelines.md` and `docs/guidelines/*` (MVI screens, data modeling, error handling via Arrow `Either`).
- Match surrounding code style; detekt (incl. ktlint formatting, Compose and Ivy-explicit rules) must pass.
- Add/adjust unit tests next to the code (JUnit4 + Kotest); use `shared/data/core-testing` fakes where available.
- Prefer new code in `feature/*` and `shared/*`; avoid growing `temp/*`.
- Loan balances: always use `LoanBalance`/`PeopleLedger` (`shared/domain/.../usecase/loan/`); don't re-implement total/paid/remaining. AI import and People details are in `ARCHITECTURE.md` §5-8.
