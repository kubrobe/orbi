# Orbi design system — MASTER

Source of truth for every screen. Code lives in `app/src/main/java/com/kubrobe/orbi/ui/theme/`.
Rules follow the `ui-ux-pro-max-mobile` skill (accessibility and touch first).

## Style
- **Richer glass**: real backdrop blur (Haze; tinted fallback below Android 12) on the floating bar, accent themes Gold (default, matches the icon), Teal, Violet, Lime, Graphite picked in Settings, dark and light themes (follows the system by default).
- Background: slowly drifting radial light "blobs" (teal, aqua, indigo) on a deep ink (dark) or mist (light) base. Static when the phone's animations are off.
- Glass surfaces: vertical gradient fill (white 13%→5% dark / 78%→52% light) + 1dp gradient border (light top edge).
- One primary action per screen, filled with the accent color.

## Color tokens (`GlassColors`)
| Token | Dark | Light | Use |
|---|---|---|---|
| background | #05161A | #F2FBFA | screen base |
| accent | #2DD4BF | #0F766E | primary action, selection |
| onAccent | #05161A | #FFFFFF | text on accent |
| textPrimary | #F1FFFD | #062A2E | main text |
| textSecondary | #B4D6D2 | #3D5F62 | labels, captions (≥ 4.5:1) |
| expense | #FDA4AF | #BE123C | errors, negative balances |
| income | #6EE7B7 | #047857 | top-ups |
Category/wallet colors: `AccentPalette` (11 colors) picked by index; always paired with an icon and a text label (never color alone).

## Typography
Plus Jakarta Sans (OFL), weights 400–800. Material 3 roles only (`MaterialTheme.typography.*`), no hard-coded sizes.
Money always uses tabular digits: `style.tabular()`.

## Spacing & shape
- 4/8dp rhythm. Screen gutters 20dp. Section gaps 12–16dp.
- Corners: 28dp (hero/bars), 22dp (cards), 16dp (rows, keys), pills for chips.
- Touch targets ≥ 48dp everywhere (chips, keys, nav items, rows).

## Motion
- Entrance: rise 24dp + fade, 420ms, 40ms stagger per item (`Modifier.enterAnimation(index)`).
- Press: spring scale to 0.97 (`GlassCard`).
- Numbers: balances count up/down with a soft spring (`animatedLong`).
- Tabs cross-fade with a slight scale; the Add screen grows out of the + button (spring) and shrinks back into it; exits are faster than entrances.
- Saving: the amount flies down into the selected wallet, the wallet chip pulses, its balance ticks down, the Save button turns green with a check.
- Wallet cards: drag or tap flies the top card away and the next springs forward; dots show the position; TalkBack gets a "next wallet" action.
- Haptics (`rememberHaptics`): key tap, select tick, save confirm, error reject, goal reached; one Settings switch turns them off.
- Everything respects "Remove animations" (`LocalReducedMotion`).

## Charts
- Donut for categories: max 5 slices + "everything else", 2.5° gaps, 26dp ring, total in the center.
- Every chart has a table/text version (legend rows with amount + %, average and highest day) and a content description.
- Daily bars: today = accent, past = accent 55%, future = faint; dashed line = daily limit.
- Budget ring on Home: accent (on track), amber (careful), red (over) — always with a warning icon + sentence.

## Money
Stored as `Long` minor units + `CurrencyCode`. UZS/KRW have 0 decimals, USD 2. Display: `125 000 so‘m`, `₩12,000`, `$12.50`.

## Pre-delivery checklist
Run the checklist in the `ui-ux-pro-max-mobile` skill before each day's release (contrast in both themes, 48dp targets, reduced motion, largest font size, safe areas).
