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
- [ ] **Day 3** — SMS + notification auto-capture (Humo, Uzcard, Payme, Click), parser with tests from real samples, review inbox for low-confidence captures, Realme battery/autostart setup screen.
- [ ] **Day 4** — Glance widget (2×2, wallet balances, glass look), fingerprint lock (BiometricPrompt), recurring payments (WorkManager), savings goals.
- [ ] **Day 5** — cloud backup (encrypted, Supabase), AI proxy (Cloudflare Worker; key never in the app), auto-categorize, weekly insights, chat.
- [ ] **Day 6** — receipt scanning (ML Kit on-device OCR), voice input (SpeechRecognizer), streaks, motion polish.
- [ ] **Day 7** — security review (`sharp-edges` skill + Android checklist), bug fixes, README screenshots, signed release APK.

## Known simplifications
- Conversions use today's CBU rate, not the rate on the day of each expense.
- Day 1 and Day 2 were written without a local build; first build may need small fixes.

## Open inputs needed from Najmiddin
- 3–5 real bank SMS / notification samples (numbers replaced with X) — before Day 3.
- Free AI API key — before Day 5.

## Rules
- Follow `design-system/MASTER.md` and the `ui-ux-pro-max-mobile` checklist.
- Validate in the repository layer, not only in the UI.
- No secrets in the repo (`secrets.properties` is git-ignored).
- No Android auto-backup of financial data (`allowBackup=false`).
- Each day: update this file's checklist and the version name.

## How to run
Open the folder in Android Studio → let Gradle sync → plug in the phone (USB debugging on) → Run ▶.
Unit tests: `./gradlew test`.
