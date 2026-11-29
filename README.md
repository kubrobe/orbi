# Orbi

A personal expense tracker for Android with a glassmorphism design, built in a one-week sprint.

- Wallets (cash, card, e-wallet) with live balances in UZS, KRW and USD
- Fast expense entry with a custom keypad, categories and notes
- History grouped by day, with undo on delete
- English, O‘zbekcha and Русский
- Dark and light themes, smooth motion that respects "remove animations"
- Your data stays on the phone (no Android cloud backup of financial data)

Coming this week: budget and "safe to spend today", stats, exchange rates, SMS auto-capture, home-screen widget, fingerprint lock, AI insights, receipt scanning. See [PLAN.md](PLAN.md).

## Tech
Kotlin · Jetpack Compose (Material 3) · Room · DataStore · Navigation Compose · MVVM with unidirectional data flow.

## Run
1. Open in Android Studio and let Gradle sync.
2. Connect an Android phone (8.0+) with USB debugging on.
3. Press Run.

Design rules: [design-system/MASTER.md](design-system/MASTER.md). Fonts: Plus Jakarta Sans and Space Grotesk (SIL Open Font License).
