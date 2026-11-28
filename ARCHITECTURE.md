# ARCHITECTURE

Verified against the codebase at git `eb08c930` (v2026.10.22). Anything not verified is marked **UNKNOWN**.
Paths are relative to the repo root (`ivy-wallet/`).

## 1. Module structure (`settings.gradle.kts`)

| Area | Modules |
|---|---|
| App shell | `:app` (applicationId `com.ivy.wallet`, Hilt + KSP + Room compiler) |
| Data | `:shared:data:core` (Room DB, DAOs, repositories, backup), `:shared:data:model`, `:shared:data:core-testing`, `:shared:data:model-testing` |
| Domain | `:shared:domain` (use cases, e.g. `usecase/csv`, `usecase/account`, `usecase/category`, `usecase/exchange`, `usecase/wallet`) |
| Shared UI / base | `:shared:base`, `:shared:common-ui`, `:shared:ui:core`, `:shared:ui:navigation`, `:shared:ui:testing` |
| Feature screens | `:feature:{accounts, attributions, balance, budgets, categories, contributors, disclaimer, edit-transaction, exchange-rates, features, home, import-data, loans, main, onboarding, piechart, planned-payments, releases, reports, search, settings, transactions}` |
| Widgets | `:widget:{add-transaction, balance, shared-base}` |
| Legacy | `:temp:legacy-code`, `:temp:old-design` (deprecated code still in use, e.g. legacy `CSVImporter`) |
| CI tooling | `:ci-actions:*` |

- Import/export UI lives in `feature/import-data` (`csv/` = new CSV wizard, `csvimport/` = import-source picker + legacy flow).
- Loans UI: `feature/loans` (`loan/`, `loandetails/`). Tags have **no** dedicated feature module (UNKNOWN where tag UI lives; data side is `TagRepository`, `TagDao`, `TagAssociationDao` in `shared/data/core`).
- Screen pattern: MVI/UDF, Compose-runtime ViewModels producing one view-state and handling events (`docs/guidelines/Screen-Architecture.md`).
- Layering docs: `docs/guidelines/Architecture.md`, `Data-Modeling.md`.

## 2. Room database

- Class: `shared/data/core/src/main/java/com/ivy/data/db/IvyRoomDatabase.kt`, DB file `ivywallet.db`, **version 130**, `exportSchema = true`.
- Schemas: `shared/data/core/schemas/com.ivy.data.db.IvyRoomDatabase/<version>.json` (latest `130.json`).
- Migrations: manual `Migration105to106 … Migration129to130_LoanIncludeNote` in `shared/data/core/src/main/java/com/ivy/data/db/migration/` (some imported from `com.ivy.domain.db.migration`) plus one `AutoMigration(121→122)`.
- Entities registered: Account, Transaction, Category, Settings, PlannedPaymentRule, User, ExchangeRate, Budget, Loan, LoanRecord, Tag, TagAssociation.
- Entity dir: `shared/data/core/src/main/java/com/ivy/data/db/entity/`. All use UUID ids (type converters in `db/RoomTypeConverters.kt`).
- **No `@ForeignKey` or `indices` are declared on any entity** (grep verified). Relationships below are logical (by id), not enforced by SQLite.
- Obsolete cloud-sync fields (`isSynced`, `isDeleted`, `lastSyncTime`) are kept "for backwards compatibility" in backups.

### `transactions` — `entity/TransactionEntity.kt`
PK `id: UUID`. Fields: `accountId: UUID`, `type: TransactionType`, `amount: Double`, `toAccountId: UUID?`, `toAmount: Double?`, `title: String?`, `description: String?`, `dateTime: Instant?`, `categoryId: UUID?`, `dueDate: Instant?`, `recurringRuleId: UUID?`, `paidForDateTime: Instant?`, `attachmentUrl: String?`, `loanId: UUID?`, `loanRecordId: UUID?`, `isSynced`, `isDeleted`.
Logical links: `accountId`/`toAccountId` → accounts, `categoryId` → categories, `recurringRuleId` → planned payment rules, `loanId` → loans, `loanRecordId` → loan_records.

### `accounts` — `entity/AccountEntity.kt`
PK `id`. Fields: `name`, `currency: String?`, `color: Int`, `icon: String?`, `orderNum: Double`, `includeInBalance: Boolean`, `isSynced`, `isDeleted`.

### `categories` — `entity/CategoryEntity.kt`
PK `id`. Fields: `name`, `color: Int`, `icon: String?`, `orderNum: Double`, `isSynced`, `isDeleted`.

### `tags` — `entity/TagEntity.kt`
PK `id`. Fields: `name`, `description: String?`, `color: Int`, `icon: String?`, `orderNum: Double`, `dateTime: Instant` (JSON key `creationTime`), `isDeleted`, `lastSyncedTime: Instant` (JSON key `lastSyncTime`).

### `tags_association` — `entity/TagAssociationEntity.kt`
Composite PK (`tagId`, `associatedId`). Fields: `tagId: UUID` → tags, `associatedId: UUID` (id of the tagged item; transactions per `TagRepository`/DAO usage, exact set of associable types UNKNOWN), `lastSyncedTime`, `isDeleted`.

### `loans` — `entity/LoanEntity.kt`
PK `id`. Fields: `name`, `amount: Double`, `type: LoanType`, `color: Int`, `icon: String?`, `orderNum: Double`, `accountId: UUID?`, `note: String?`, `dateTime: LocalDateTime?`, `isSynced`, `isDeleted`.

### `loan_records` — `entity/LoanRecordEntity.kt`
PK `id`. Fields: `loanId: UUID` → loans, `amount: Double`, `note: String?`, `dateTime: Instant`, `interest: Boolean`, `accountId: UUID?`, `convertedAmount: Double?`, `loanRecordType: LoanRecordType` (default `DECREASE` to keep old backups valid), `isSynced`, `isDeleted`.

### DAOs
`db/dao/read/*Dao.kt` (queries), `db/dao/write/Write*Dao.kt` (writes), `db/dao/fake/*` (tests). Repositories: `shared/data/core/src/main/java/com/ivy/data/repository/` (`AccountRepository`, `CategoryRepository`, `TransactionRepository`, `TagRepository`, …; **no LoanRepository** — loans are accessed via `LoanDao`/`WriteLoanDao`).

## 3. Import / export pipelines

### 3a. Full JSON backup (all entities) — `shared/data/core/src/main/java/com/ivy/data/backup/`
- Files: `BackupDataUseCase.kt`, `IvyWalletCompleteData.kt`, `ImportResult.kt`.
- **Export** (`exportToFile` → `generateJsonBackup`): reads all DAOs, serializes `IvyWalletCompleteData`, writes a temp `data*.json` in `cacheDir` **encoded UTF‑16**, zips it to the chosen URI, then clears the cache dir.
- **JSON top-level keys**: `accounts`, `budgets`, `categories`, `loanRecords`, `loans`, `plannedPaymentRules`, `settings`, `transactions`, `sharedPrefs` (map: `SHOW_NOTIFICATIONS`, `APP_LOCK_ENABLED`, `HIDE_CURRENT_BALANCE`, `TRANSFERS_AS_INCOME_EXPENSE`), `tags`, `tagAssociations`. All default to empty. Per-entity keys are the `@SerialName`s in section 2.
- **Import** (`importBackupFile`): tries unzip (must contain exactly one `.json`), falls back to reading the file raw as UTF‑16; then `importJson`.
  1. `accommodateExistingAccountsAndCategories`: accounts/categories whose **name** matches an existing one have their backup UUID string-replaced with the existing id in the whole JSON.
  2. `insertDataToDb` (batch): `transactionWriter.saveMany` (`@Upsert`), then accounts (`accountRepository.saveMany`, entities mapped to domain; invalid ones dropped via `mapNotNull`), budgets, categories, loans, loanRecords, tags, tagAssociations (`@Insert(REPLACE)` lists), plannedPaymentRules; settings are **deleted then replaced**; sharedPrefs restored.
  3. Errors are swallowed and return an empty `ImportResult`; `DataWriteEvent.AllDataChange` is always posted.
- Tests: `shared/data/core/src/test/.../BackupDataUseCaseTest.kt`, `src/androidTest/.../BackupDataUseCaseAndroidTest.kt`.

### 3b. CSV export — `shared/domain/src/main/java/com/ivy/domain/usecase/csv/{ExportCsvUseCase,IvyCsvRow}.kt`
- Header columns (exact, in order): `Date, Title, Category, Account, Amount, Currency, Type, Transfer Amount, Transfer Currency, To Account, Receive Amount, Receive Currency, Description, Due Date, ID`.
- Separator `,`, newline `\n`, numbers `#,##0.00` (English locale), dates ISO local date-time. Settled transactions fill `Date`; unsettled fill `Due Date`. Transfers have `Amount = 0.00` and use the transfer/receive columns. Category/account are exported by **name**.
- Only transactions are exported (no tags, loans, budgets). Test: `ExportCsvUseCasePropertyTest.kt`.

### 3c. CSV import (two paths)
- **Entry/UI**: `feature/import-data/.../csvimport/ImportViewModel.kt` (`uploadFile`): non-`.csv` files go to `BackupDataUseCase.importBackupFile`; `.csv` goes to the legacy flow below. Charset: `ImportType.IVY` → UTF‑16, others UTF‑8.
- **Legacy importer** (used by `ImportViewModel`): `temp/legacy-code/.../deprecated/logic/csv/CSVImporter.kt`; sources enumerated in `.../csv/model/ImportType.kt` (IVY, MONEY_MANAGER, WALLET_BY_BUDGET_BAKERS, SPENDEE, MONEFY, ONE_MONEY, BLUE_COINS, KTW_MONEY_MANAGER, FORTUNE_CITY, FINANCISTO). Uses OpenCSV, skips 1 header line, column mapping via `RowMapping`; saves **row by row** through `transactionRepository.save`. Exact per-source column names: UNKNOWN (not reviewed).
- **New wizard**: `feature/import-data/.../csv/` (`CSVViewModel`, `CSVScreen`) + `csv/domain/CSVImporterV2.kt`, `ParseFields.kt`, `ParseStatus.kt`. User maps columns (important: type, amount, date, account, account currency; transfer: to account/amount/currency; optional: category, title, description) onto parsed rows. Importer drops the header, parses each row, creates missing accounts/categories (match by case-insensitive name, assigns palette colors), skips rows with unparseable type/amount/date/account or amount ≤ 0 (reported in `failedRows`, 1-based line incl. header), then saves **one transaction at a time** via `transactionRepository.save` (**no batching**). New transaction ids are random UUIDs. Whether `CSVViewModel` is wired into navigation: UNKNOWN.
- CSV import does not read or create tags, loans, or loan records.

## 4. Fork-specific changes vs upstream Ivy Wallet
- `git remote origin` = `https://github.com/chan9an/ivy-wallet`; branch `main`; working tree clean.
- `git log` shows only upstream authors/bots (Iliyan Germanov, Ivy Bot, github-actions, dependabot, …); **no commits by the fork owner and no local modifications were found**. HEAD `eb08c930` is upstream's "Automatic release: v2026.10.22 (207)".
- Conclusion: no fork-specific code changes detected. Whether upstream history was rewritten or squashed: UNKNOWN.
- Upstream context from git history: project was marked "No Longer Maintained" (`033f1723`). The README/CONTRIBUTING banners were removed in this fork (the in-app shutdown card had already been dropped upstream). The upstream Firestore poll (`feature/poll/*`, `PollScreen`, vote card) was removed too; no Firestore dependency remains.

## 5. AI JSON import (Phase 1: contract, parser, prompt) — `shared/domain/src/main/java/com/ivy/domain/usecase/aiimport/`
- `AiImportSchema.kt`: wire DTOs. Top level `{"version": 1, "transactions": [...]}` (a bare array or a single transaction object is also accepted).
- Transaction keys: `type` (`expense|income|transfer|split|borrowed|repayment`; aliases `borrow`, `settle`/`settle_up`/`settlement`/`repaid`), `account`, `toAccount` (transfer), `amount`, `category`, `title`, `note`, `dateTime` (`yyyy-MM-ddTHH:mm`, offset/space/date-only also read), `splits: [{person, amount}]` (split), `person` (borrowed, repayment; a repayment has no category, a given one is ignored with a warning).
- `AiImportParser.parse(text, context): Either<AiImportParseError, List<AiImportItem>>`: finds balanced JSON blocks in sloppy text (fences, prose, smart quotes), `BigDecimal` amounts (rejects 0/negative/ambiguous like `"1,5"`), case-insensitive trimmed name matching, per-item `issues` (ERROR blocks saving, WARNING doesn't). Splits merge the same person case-insensitively and may not exceed the total; `AiImportItem.personalShare` = amount − shares.
- `AiPromptBuilder.build(context, customInstructions = "")`: the copy-paste prompt. Rules explicitly require `split` (never `note`/`title`) whenever the user paid for other people, even with no known people or a 0 personal share; examples cover group split, paying 100% for friends, `borrowed` and `repayment`. Non-blank custom instructions are appended in an "extra instructions" section. `AiImportContextLoader.load()` reads accounts/categories (`AccountRepository`, `CategoryRepository`), people (names of all `loans`), base currency (`SettingsDao`) and now/zone (`TimeProvider`).
- Phase 1 touches no persistence.

## 6. AI JSON import (Phase 2: planner + atomic saver) — same package
- **No schema change** (DB stays v130): everything uses `transactions`, `loans`, `loan_records`.
- `AiImportPlanner.plan(items, context, existingLoans, loansCategoryId): Either<AiPlanError, AiImportPlan>` is pure. `AiImportPlan` lists only **new** rows (`transactions`, `loans`, `loanRecords`) plus `balanceChanges` per person (net: + they owe me, − I owe them). Existing loans/records are never modified; owed = `loan.amount` + INCREASE − DECREASE (`convertedAmount ?: amount`).
- **Person ledger** = loans whose name matches case-insensitively (trim, collapsed whitespace), across existing loans and earlier items of the same batch. Only loans whose account currency (null → base currency) equals the paying account's are reused; otherwise a new loan is created. Transfers between different currencies are refused (`AiPlanError.Unsupported`), no exchange rates are guessed.
- `split`: EXPENSE of the personal share in `category` (skipped if 0) + each friend's share as loan-linked EXPENSE(s) in the "Loans" category. A friend's share first nets against what I owe them (DECREASE records on open BORROW loans), the rest goes onto a LEND loan: the open one, else the latest (re-opens a settled loan via an INCREASE record), else a new loan (loan amount = share, its transaction has `loanId` only). Total debited from `account` = full amount.
- `borrowed`: EXPENSE of the full amount in `category` + loan-linked INCOME(s) of the same total on the same account (account nets to 0). The INCOME(s) first net down what they owe me (DECREASE on open LEND loans), the rest increases/creates a BORROW loan.
- Loan transaction types follow the loans screens (`LoanTransactionsCore`): LEND increase / BORROW decrease = EXPENSE; BORROW increase / LEND decrease = INCOME. Each record's transaction carries `loanId` + `loanRecordId`; titles are `"<title> (<person>)"`, notes/timestamps come from the item, so every change is its own history entry.
- New loans use color `0xFF45E6E6` (in-app default index 4), account = paying account, `orderNum` = max existing + 1.
- `LoansCategoryResolver` (`LoansCategoryProvider`, bound in `IvyCoreBindingsModule`): first category whose name contains "loan", else creates "Loans" (via `CategoryRepository`). It runs **before** the write transaction.
- `AiImportSaver.save(items, context)`: (1) dry-run validation, (2) resolve "Loans" category, (3) inside `DbTransactionRunner.runInTransaction` (`shared/data/core/.../db/DbTransactionRunner.kt`; Room impl `RoomDbTransactionRunner` uses `db.withTransaction`, Hilt-bound) read loans + records, plan, then `saveMany` loans → loan records → transactions, (4) after commit post `DataWriteEvent.AllDataChange`. A throw rolls everything back (`AiImportSaveError.WriteFailed`) and nothing is posted. `preview()` plans without writing.
- **Verified: how loan-linked transactions affect stats.** Home income/expense (`HomeViewModel.loadIncomeExpenseBalance` → `CalcIncomeExpenseAct` → `AccTrnsAct` → `TransactionRepository.findAllByAccountAndBetween`/`findAllToAccountAndBetween` → `AccountValueFunctions.income/expense`) selects by account, date and type only. No query or function in `temp/legacy-code/.../domain/action/{wallet,account}`, `shared/domain/.../usecase/{wallet,account,category}` mentions loans, and `loanId` appears in `TransactionDao` only in the loan finder queries. So loan-linked transactions **count as normal income/expense and as account balance**, exactly like transactions made on the loans screens. Consequences: the `borrowed` pair shows the amount as both Home expense and income (net 0 on balance); split friend shares show as expense in "Loans". Category budgets/stats for the user's real category only count the personal share (borrowed: the full amount, as it is the user's expense). The Loans category absorbs the loan legs. Whether Reports/Budgets exclude the Loans category: UNKNOWN (not reviewed).
- `repayment` (settle up; `person`, `account`, `amount`): loan-linked legs only, no category expense. The direction is inferred from the person's open balances at that point of the batch (currency-compatible loans only): net > 0 or nothing owed → they paid me, INCOME legs, DECREASE records on their LEND loans; I owe them → I paid, EXPENSE legs, DECREASE records on my BORROW loans. Anything beyond what was owed is netted the other way (a BORROW/LEND loan for the excess, same account) so the account always moves by the full amount. Nothing owed or an excess adds a `PlanWarning` (`AiImportPlan.warnings`, non-blocking) and the exact before → after is in `balanceChanges`. Limitation: with no open balance it is always treated as money received; there is no explicit direction key in the JSON.
- Tests: `shared/domain/src/test/.../aiimport/{AiImportPlannerTest,AiImportSaverTest}.kt`.

## 7. AI JSON import (Phase 3: paste & preview UI)
- **Navigation:** `data object AiPasteScreen : Screen` in `shared/ui/navigation/.../Screens.kt` (non-legacy, Material3), routed in `app/src/main/java/com/ivy/IvyNavGraph.kt` to `com.ivy.importdata.aiimport.AiPasteScreen`.
- **Home entry point:** `feature/home/.../HomeMoreMenu.kt` → "Quick access" has a new third row with an "AI import" button (icon `shared/ui/core/.../drawable/home_more_menu_ai_import.xml`, strings `ai_import*` in `shared/ui/core/.../values/strings.xml`). No extra shortcut on the Home screen itself, to keep its layout unchanged.
- **Code:** `feature/import-data/src/main/java/com/ivy/importdata/aiimport/`: `AiPasteViewModel` (`ComposeViewModel<AiPasteState, AiPasteEvent>`, Hilt), `AiPasteState`, `AiPasteEvent`, `AiPasteScreen` (stateless `AiPasteUi` + `AiPasteScreen` wrapper). Domain additions: `AiImportContextProvider` (implemented by `AiImportContextLoader`, bound in `IvyCoreBindingsModule`), `AiImportItem.raw` (`AiRawInput`: the AI's literal text, used to prefill editable cards).
- **Flow:** `INPUT` (Copy AI Prompt: ViewModel builds (with the saved custom instructions) the prompt from live data via `AiImportContextProvider` + `AiPromptBuilder`, the UI writes it to the clipboard and answers `PromptCopied`; paste box, Paste from clipboard, Parse; parse errors shown inline) → `PREVIEW` (one editable card per item: type badge, title, amount, `yyyy-MM-dd HH:mm` date/time, account/to-account/category dropdowns, borrowed person, split friends with add/remove and read-only "Your share", per-card issues, delete; below: balances before → after from `AiImportSaver.preview()`; **Save all** only enabled when every card has no ERROR issue and the batch plans successfully) → `SAVED` ("Saved N transactions", Back to Home / Paste another batch).
- **Editing model:** cards are plain-text drafts. After every edit all drafts are serialized to JSON and re-validated by `AiImportParser`, so edits follow exactly the paste rules (case-insensitive names, `BigDecimal` split math). Choosing an account/category from a dropdown writes its exact name. The transaction type is not editable (delete the card and re-paste instead).
- **Save:** `AiImportSaver.save()` (Section 6); on failure the cards stay and the error is shown. Navigation back uses `Navigation.back()` from the composable (the ViewModel doesn't touch navigation).
- Tests: `feature/import-data/src/test/java/com/ivy/importdata/aiimport/AiPasteViewModelTest.kt` (`ComposeViewModelTest` + `runTest`).
- **Verification status:** Phase 3 code was written without compiling or running anything (device constraint). Not yet built: `:feature:import-data`, `:feature:home`, `:app`, `:shared:domain` changes (`AiRawInput`, `AiImportContextProvider`), and `AiPasteViewModelTest`. Run `./gradlew :shared:domain:testDebugUnitTest :feature:import-data:testDebugUnitTest detekt` on a full machine.

## 8. People & splits ledger (Phase 4)
- **Shared balance helper** — `shared/domain/src/main/java/com/ivy/domain/usecase/loan/`:
  - `LoanBalance.of(loanAmount, records)` → `total` (amount + INCREASE), `paid` (DECREASE), `remaining`, `percentPaid`, `isSettled`. `BigDecimal`, interest records ignored, `convertedAmount ?: amount`. This is the math that used to live in `LoanViewModel.calculateAmountPaidAndTotalAmount`; **`LoanViewModel` now calls it**, and `AiImportPlanner.owed()` (Section 6) delegates to it, so Loans, People and AI import compute identical balances. Note: the planner now also ignores interest records, like the Loans screen.
  - `PeopleLedger.group(loans: List<LoanWithRecords>)` → `PeopleSummary` (people, `totalOwedToYou`, `totalYouOwe`). Grouping key `personKey(name)` (trim, collapse whitespace, lowercase; also used by the planner). Per person: `owedToYou` (remaining on LEND loans), `youOwe` (BORROW), `net`, `isSettled` (net = 0). Order: open people by largest |net|, then settled, ties by name. Totals are plain sums per loan, as in the Loans screen header; no currency conversion (mixed currencies are summed as-is).
- **Screen** — `feature/loans/src/main/java/com/ivy/loans/people/`: `PeopleViewModel` (`ComposeViewModel<PeopleState, PeopleEvent>`, reads `LoanDao`, `LoanRecordDao`, `SettingsDao`, reloads whenever the screen is shown), `PeopleState`, `PeopleEvent` (`ToggleShowSettled`, `TogglePerson`), `PeopleScreen`/`PeopleUi`.
  - Header: "Owed to you" / "You owe" totals. List: one card per person with "Owes you X" / "You owe X" / "Settled"; settled people are hidden unless the "Show settled people (N)" switch is on.
  - Tapping a person expands each of their loans: paid / total / remaining, itemized history (initial amount + every record, newest first, interest records labeled), and **Open and settle up**, which navigates to `LoanDetailsScreen(loanId)` where repayments into any account are recorded (existing loans logic).
- **Navigation:** `data object PeopleScreen : Screen` in `shared/ui/navigation/.../Screens.kt`; routed in `app/.../IvyNavGraph.kt` to `com.ivy.loans.people.PeopleScreen`. **Home entry:** `HomeMoreMenu.kt` third Quick-access row: "AI import" and "People" (Loans is in the row above). Icon `home_more_menu_people.xml`, strings `people*` in `shared/ui/core/.../strings.xml`.
- Tests (written, not run): `shared/domain/src/test/.../usecase/loan/PeopleLedgerTest.kt`, `feature/loans/src/test/.../people/PeopleViewModelTest.kt`.
- **Verification status:** like Phases 3, nothing from Phase 4 has been compiled or tested (device constraint). Needs a full build: `:shared:domain`, `:feature:loans`, `:feature:home`, `:app`, then `./gradlew testDebugUnitTest detekt`. Likely first failures to check: ktlint import order/line length, `ComposeViewModelTest` (Paparazzi) environment.

## 9. Repayment & prompt customizer (follow-up)
- **Repayment in the UI:** `AiPasteViewModel` maps `repayment` cards like `borrowed` ones (editable person, account dropdown, amount, date/time, no category); the "Balances with people" section shows the live before → after, and `AiPasteState.planWarnings` shows `PlanWarning`s in orange.
- **Prompt customizer:** collapsible "Customize prompt" section on `AiPasteScreen` (text box + "Reset to default"). The text is stored on-device by `AiPromptSettings` (interface in `shared/domain/.../aiimport/`, implemented by `SharedPrefsAiPromptSettings` in `feature/import-data/.../aiimport/` with its own SharedPreferences file `ivy_ai_import_prefs`, Hilt-bound in `AiImportBindingsModule`; not part of the JSON backup). It is saved on every edit and appended to the prompt on **Copy AI Prompt**. "Default" means no extra text.
- Tests (written, not run): new cases in `AiImportParserTest`, `AiImportPlannerTest`, `AiPromptBuilderTest`, `AiPasteViewModelTest`.
- **Verification status:** not compiled or run (device constraint). Needs `./gradlew :shared:domain:testDebugUnitTest :feature:import-data:testDebugUnitTest detekt`.

## 10. Haptics (app-wide)
- **Engine** — `shared/ui/core/src/main/java/com/ivy/ui/haptics/`:
  - `AppHaptics` (`tick`, `click`, `success`, `warning`/`delete`), `HapticKind`, `NoOpAppHaptics` (default, so previews/tests are silent), `LocalAppHaptics` (static CompositionLocal), `ProvideAppHaptics(isEnabled) { }`, and helpers `hapticOnClick(kind, onClick)` / `hapticOnValue(kind, onValue)` (pass `null` kind = no haptic) plus `AppHaptics.perform(kind)`.
  - `VibratorAppHaptics` (internal): on Android 11+ with supported hardware it plays `VibrationEffect.Composition` primitives: tick = `PRIMITIVE_TICK`, click = `PRIMITIVE_CLICK`, success = `CLICK` + `QUICK_RISE`, warning = two `THUD`s. Otherwise it falls back to `View.performHapticFeedback` (`CLOCK_TICK`, `VIRTUAL_KEY`, `CONFIRM`/`CONTEXT_CLICK`, `REJECT`/`LONG_PRESS`). Nothing plays when the app setting is off or the system "touch feedback" setting is off; failures are swallowed. The `VIBRATE` permission was already declared in `app/src/main/AndroidManifest.xml`.
- **Setting** — `SharedPrefs.HAPTICS_ENABLED` (`"haptics_enabled"`, default `true`, i.e. missing = on), read on every haptic so toggling applies instantly. Settings → "Haptic feedback" switch (`SettingsViewModel` / `SettingsEvent.SetHapticsEnabled` / `SettingsState.hapticsEnabled`, row via `AppSwitch`); turning it on plays a `success` sample, turning it off a last `tick`. It is not part of the JSON backup (only 4 pref keys are exported).
- **Provider** — `RootActivity` wraps the whole `setContent` in `ProvideAppHaptics { sharedPrefs.getBoolean(HAPTICS_ENABLED, true) }`.
- **Where haptics are wired** (shared components, so legacy screens get them without edits):
  - `tick`: `IvySwitch`, `IvyCheckbox(WithText)`, old-design `Switch`/`Checkbox`, Settings toggle rows, bottom bar tabs (`MainBottomBar`, `LoanBottomBar`), amount keypad (`AmountModal.circleButtonModifier`), dropdown choices and friend add/remove in `AiPasteScreen`, "show settled" switch in `PeopleScreen`.
  - `click`: `IvyButton`, `IvyCircleButton` (default; also the main + FAB), `CircleButton*`, `IvyOutlinedButton*`, old-design `Button`/`IconButton`, Settings navigation rows, Home quick-access buttons, `AiPasteScreen` buttons (Copy AI Prompt, Parse, paste, customizer expand, back) and `PeopleScreen` expand/open loan.
  - `success`: `ModalPositiveButton` (and so `ModalSave`/`ModalAdd`/`ModalCheck`/`ModalSet`, e.g. saving a transaction or recording a loan repayment), AI import saved.
  - `warning`: `ModalNegativeButton` (delete confirmations), `ModalDelete`, `DeleteButton`, deleting an AI preview card, AI parse/save errors.
  - Components expose an optional `haptic: HapticKind?` parameter (`null` = none) to override the default.
  - Not wired (plain `clickable`s in individual legacy screens, left unchanged on purpose): e.g. the three add-transaction speed-dial buttons, list item taps, most Settings sub-rows with custom `clickable`s.
- Tests (written, not run): `shared/ui/core/src/test/.../haptics/AppHapticsTest.kt` (mapping logic only; actual vibration needs a device).
- **Verification status:** not compiled or run (device constraint). Check on a full build: new imports/ordering (ktlint), `RootActivity` re-indentation, and on a real device that the primitives feel right.
