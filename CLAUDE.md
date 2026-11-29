# Orbi — notes for AI assistants

Read `PLAN.md` first: it has the product, architecture, versions, the 7-day plan with what is done, and open inputs.
Design rules: `design-system/MASTER.md` (follow the `ui-ux-pro-max-mobile` checklist). Security review: `sharp-edges` skill + Android checks.

Hard rules:
- Money is `Long` minor units + `CurrencyCode`; never Double. Conversions use BigDecimal (`domain/Rates.kt`).
- Validate in the repository layer, not only in the UI.
- Never store verification-code messages; read notifications only from apps the user enabled.
- Never commit real statements, notification texts or secrets; tests use invented data.
- Every user-facing string exists in English, Uzbek (Latin) and Russian.
- The project has never been compiled in CI; the owner builds in Android Studio. Keep changes compile-safe and say what couldn't be verified.
