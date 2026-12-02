# Neo Ledger

A personal, offline **money manager for Android**, written in 100 % Kotlin and Jetpack Compose, with a tactile
"Neo-Hardware" interface: rotary dials, keycaps, rocker switches, dot-matrix gauges, haptics and soft mechanical
sounds. Your data stays on the device: there is no account, sync, analytics or crash reporting.

## What it does
- Accounts (bank, cash, UPI) and **credit cards** with statement/due dates, safe-spend caps, reminders and a
  pay-bill latch, in one Accounts hub.
- Transactions, categories, tags, budgets, planned payments, loans and a **People** ledger for splits.
- **Quick Log**: copy a prompt (with your exact accounts, cards and categories) to any AI, paste its JSON back,
  review and save.
- Reports, pie charts, batch delete, tactile filter drawers, privacy veil for amounts.
- Local JSON backup and CSV export/import.

## Documentation
- [`ARCHITECTURE.md`](ARCHITECTURE.md): modules, Room schema, import/export, every feature's design and what was
  verified.
- [`DESIGN.md`](DESIGN.md): the Neo-Hardware design system (tokens, components, motion, haptics).
- [`CLAUDE.md`](CLAUDE.md): rules for working in this repository (data compatibility first).
- [`docs/`](docs/): developer guidelines (screen architecture, data modeling, error handling, testing).

## Build
Requirements: JDK 17+, the latest stable Android Studio.

```
./gradlew :app:assembleDebug      # debug APK
./gradlew testDebugUnitTest       # unit tests
./gradlew detekt                  # static analysis
```

## License
GPL v3, see [`LICENSE`](LICENSE). This project is a derivative of an open-source GPL v3 codebase; the original
copyright notices in `LICENSE` are kept as the license requires.
