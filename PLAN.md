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
- [x] **Day 4** — **Fingerprint lock** (off by default; BiometricPrompt with the phone's PIN/pattern as fallback; asks again after immediately / 30 s / 1 min / 5 min away; FLAG_SECURE blanks Recents and blocks screenshots while on). **Recurring payments** (weekly / monthly / yearly expenses and top-ups, optional end date, per-payment auto-add or remind, due-day notification, missed dates caught up with their real dates via WorkManager, idempotent per occurrence; DB v3). **Savings goals** (name, target, currency, optional deadline, icon + colour; adding money moves it out of a wallet, withdrawing puts it back; not counted as spending; ring + "X left, ~Y/month"; Home section + own screen; DB v4). **Glance widget** (2×2 up to 4×2: total, safe to spend today, wallets, "+ Expense"; amounts can show •••• while the lock is on). Tests: lock policy, recurrence dates, goal math. GitHub Actions build check added.
- [x] **Day 4.5 — design + animation upgrade** ("richer glass"). Accent themes in Settings (Teal default, Violet, Lime, Graphite; contrast-tested in dark and light). Real backdrop blur via Haze (tinted fallback below Android 12). Space Grotesk for big amounts. Floating glass bar with a raised + button (tap = expense, long press = top up). Swipeable bank-card wallet stack on Home, each card with **Add money** (opens Top up for that wallet). Top-ups carry a source label (Salary / Gift / Cash / Other; DB v5). Category icons as white icons in coloured tiles. Add-expense animation (amount flies into the wallet, balance ticks down, save turns green). Subtle haptics (keypad, save, errors, swipes, goal reached; Settings switch). Spring screen transitions, goal-reached pop. Orbit illustration in empty states (static). New adaptive + themed app icon and animated splash (core-splashscreen). Not done: widget colours are still teal.
- [x] **Day 5** — encrypted cloud backup (`.orbi` file, PBKDF2 + AES-GCM, stored in the user's Cloudflare KV (free) or R2 through the Worker) and AI through the Worker (free Gemini key stays in the Worker; auto-categorize, weekly insights, chat). Needs the Worker deployed (see `worker/`).
- [x] **Day 6** — receipt scanning (ML Kit on-device OCR, total + shop name), voice input (Uzbek/Russian/English, in-app recognizer fallback), logging streak, motion polish, widget picker previews.
- [x] **Day 7** — security review (`sharp-edges` + Android checks): AI token now sealed with a Keystore key (older plain-text value is converted on start); release build without R8, signed from GitHub secrets by the manual "Release APK" workflow; version 0.7.0. README screenshots skipped (owner can add them).

## Known simplifications
- The Payme push-notification text format hasn't been seen yet; the parser is generic and everything unclear goes to "To review". Tune `CaptureParser` once a real notification screenshot arrives.
- The statement parser was checked against a real Payme export (50 rows; totals matched Payme's own: 3,746,725 spent / 176,000 received). Never commit real statements; tests use invented data.
- Conversions use today's CBU rate, not the rate on the day of each expense.
- Day 1 and Day 2 were written without a local build; first build may need small fixes.
- Day 4: the widget and recurring notifications use the phone's language (not Orbi's in-app language) on Android 12 and below. The widget redraws when data changes while Orbi runs, otherwise every 30 minutes, so "safe to spend today" can lag up to 30 min after midnight.
- Day 4: recurring catch-up adds at most 60 missed occurrences per payment at once.

## Open inputs needed from Najmiddin
- A screenshot of a real Payme push notification (and an ATTO one), from the notification shade.
- Free AI API key — before Day 5.

## Ideas parked
- "Don't count in budget" flag for big one-off payments (e.g. a university contract payment).

## Round 3 (stacked PRs #4 A, #5 B, #6 C, #7 D; merge in that order)
- A money core: category budgets (80% warning), wallet transfers, debts with reminders, rates screen. DB v6.
- B smart tools: SMS inbox (RECEIVE_SMS, off by default, listed senders only, confirm first; sideload only), receipt photos (private, ~300 KB), weekly insight card + Sunday summary, daily reminder. DB v7.
- C data: password-encrypted .orbi backup (PBKDF2 + AES-GCM) with restore, CSV export, History search and filters.
- D UI: swipe edit/delete with undo, edit a transaction, wallet detail with shared-element card, orbit pull-to-refresh, gold confetti when a month ends under budget, animated Stats charts, gold widget.
- Not verified on a device: SMS delivery, camera, file pickers, restore, shared transition and swipe feel. Day 5 (cloud backup, AI proxy) comes after this lands.

## Budgets and alerts (PR on branch budgets-overview)
- Budgets screen: big ring for the total monthly budget (tap to set/clear, in the main currency) + slim animated bars per category. Colours: accent, amber from 80%, red when over (always also said in words).
- 80% and over-limit phone notifications now cover the total budget too (BudgetWatcher; same channel). In-app warning stays on the cards.
- AI chat context includes each category limit (spent of limit). Widget already shows the total budget ring.
- Not built: rollover (decision: resets each month).

## Rules
- Follow `design-system/MASTER.md` and the `ui-ux-pro-max-mobile` checklist.
- Validate in the repository layer, not only in the UI.
- No secrets in the repo (`secrets.properties` is git-ignored).
- No Android auto-backup of financial data (`allowBackup=false`).
- Each day: update this file's checklist and the version name.

## How to run
Open the folder in Android Studio → let Gradle sync → plug in the phone (USB debugging on) → Run ▶.
Unit tests: `./gradlew test`. GitHub Actions (`.github/workflows/build.yml`) runs unit tests and builds a debug APK on every push and PR; the APK is attached to the run.
