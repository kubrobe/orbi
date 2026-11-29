# Orbi — build plan & handoff

Read this first in any new session (human or AI). It says what exists, what's next, and the rules.

## Product
Personal expense tracker for Najmiddin (Kubrobe): Android, Kotlin + Jetpack Compose, glassmorphism (teal), dark/light, English / O‘zbekcha (Latin) / Русский. Home-screen widget shows wallet balances.
Wallets: Cash, Humo/Uzcard card, Payme/Click. Currencies: UZS, KRW, USD (Korea exchange semester, spring 2027).

## Architecture
- Single `:app` module, packages by layer/feature: `data/db` (Room), `data/prefs` (DataStore), `data/OrbiRepository`, `domain` (Money), `ui/<feature>` (Screen + ViewModel), `ui/theme`, `ui/components`.
- Manual DI: `OrbiApp.container` → `AppViewModelProvider.Factory`. (No Hilt, to keep builds simple.)
- UDF: Room `Flow` → ViewModel `StateFlow` (`stateIn`) → `collectAsStateWithLifecycle`.
- Money = `Long` minor units + `CurrencyCode`. Never Double.
- Balance = wallet.initialBalance + Σtop-ups − Σexpenses (computed in SQL, `WalletDao.observeActiveWithBalance`).
- Auto-captured rows will carry `source` + unique `externalRef` (dedupe).

## Versions
AGP 8.7.3 · Kotlin 2.1.0 · KSP 2.1.0-1.0.29 · Compose BOM 2024.12.01 · Room 2.6.1 · Navigation 2.8.5 · compileSdk/targetSdk 35 · minSdk 26 · Gradle 8.11.1. Accepting Android Studio's upgrade suggestions is fine.

## 7-day sprint
- [x] **Day 1** — project, Room DB + seed data, wallets, categories, add expense / top up (custom keypad, date, note), history with delete + undo, wallets editor (starting balance, currency lock once used), settings (language, theme), glass theme, 3 languages, Money tests.
- [x] **Day 2** — monthly budget with a chosen start day (1–28) + "safe to spend today" (left budget ÷ days left, warnings with icon + text), main currency switch (UZS/KRW/USD), CBU.uz exchange rates cached offline (BigDecimal, validated), converted totals, Stats (month switcher, category donut + table, daily bars with daily-limit line, average/highest day). Tests for budget math and conversion.
- [x] **Day 3** — Auto-capture from **app notifications** (not SMS: the user's bank SMS are only verification codes). `CaptureService` (NotificationListenerService) reads only apps the user picks; `CaptureParser` (UZ/RU/EN/KO, verification-code guard, balance skipping, direction keywords, ATTO top-up = transport). "To review" inbox with learning rules (merchant → category/wallet, app → wallet, built-in `kw:atto` → Transport) and opt-in auto-add. Setup screen: notification access, Realme battery, app picker. **Payme statement PDF import** (PdfBox-Android → word positions → `PaymeStatementParser`), dedupe against existing transactions (±15 min same amount = already in Orbi, same day = "check these"), Payme categories mapped to Orbi ones, new "Transfers to people" category. Wallet balances are now "as of" the moment you set them (`initialBalanceAt`), so imported history doesn't double-count. DB v2 with migration.
- [ ] **Day 4** — Glance widget (2×2, wallet balances, glass look), fingerprint lock (BiometricPrompt), recurring payments (WorkManager), savings goals.
- [ ] **Day 5** — cloud backup (encrypted, Supabase), AI proxy (Cloudflare Worker; key never in the app), auto-categorize, weekly insights, chat.
- [ ] **Day 6** — receipt scanning (ML Kit on-device OCR), voice input (SpeechRecognizer), streaks, motion polish.
- [ ] **Day 7** — security review (`sharp-edges` skill + Android checklist), bug fixes, README screenshots, signed release APK.

## Known simplifications
- The Payme push-notification text format hasn't been seen yet; the parser is generic and everything unclear goes to "To review". Tune `CaptureParser` once a real notification screenshot arrives.
- The statement parser was checked against a real Payme export (50 rows; totals matched Payme's own: 3,746,725 spent / 176,000 received). Never commit real statements; tests use invented data.
- Conversions use today's CBU rate, not the rate on the day of each expense.
- Day 1 and Day 2 were written without a local build; first build may need small fixes.

## Open inputs needed from Najmiddin
- A screenshot of a real Payme push notification (and an ATTO one), from the notification shade.
- Free AI API key — before Day 5.

## Ideas parked
- "Don't count in budget" flag for big one-off payments (e.g. a university contract payment).
- Edit a transaction (category/amount/date) — currently only delete + re-add.

## Rules
- Follow `design-system/MASTER.md` and the `ui-ux-pro-max-mobile` checklist.
- Validate in the repository layer, not only in the UI.
- No secrets in the repo (`secrets.properties` is git-ignored).
- No Android auto-backup of financial data (`allowBackup=false`).
- Each day: update this file's checklist and the version name.

## How to run
Open the folder in Android Studio → let Gradle sync → plug in the phone (USB debugging on) → Run ▶.
Unit tests: `./gradlew test`.
