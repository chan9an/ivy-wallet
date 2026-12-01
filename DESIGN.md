# DESIGN.md: Neo-Hardware UI handoff

Source of truth for the redesign. Visual reference: the "Neo-Hardware Finance UI" canvas (screenshots in `docs/design/`).
Read together with `ARCHITECTURE.md`. Jetpack Compose + Material3, MVI screens as today.

**Rules for the implementer**
- Don't change business logic, the DB schema or the ViewModel contracts unless a section below says so.
- Every color, size and duration comes from the tokens in section 1. Never hard-code hex values inside screens.
- Build and test after every phase (section 6). Don't start the next phase while the build is red.

---

## 1. Tokens: `shared/ui/core/src/main/java/com/ivy/ui/neo/`

### 1.1 Colors (`NeoColors.kt`)

| Token | Dark (AMOLED Obsidian) | Light (Warm Alabaster) | Use |
|---|---|---|---|
| canvas | `#0B0B0D` | `#F4F3EF` | Screen background |
| surface | `#151619` | `#FFFFFF` | Cards |
| surface2 | `#1B1C20` | `#F7F6F2` | Nested cards, avatars, knob |
| field | `#0F1012` | `#EEEDE7` | Inputs, rocker track, segmented control |
| hairline | `#262830` | `#E4E2DA` | 1dp borders, dividers |
| hairlineStrong | `#3A3C44` | `#C9C6BC` | Expanded card border, dashed "add" |
| text | `#F2F1EC` | `#121214` | Primary text |
| muted | `#8A8C94` | `#66645D` | Secondary text, decimals, labels |
| faint | `#34363D` | `#DCD9D0` | Inactive dial ticks (decor only, never text) |
| dotOff | `#23252B` | `#E9E7E0` | Unlit dot-matrix dots |
| inflow | `#8FC1A0` | `#3D7A52` | Money in, "owes you" |
| outflow | `#E5906F` | `#A9472B` | Money out, "you owe" |
| sageDot | `#8FC1A0` | `#6E9C7C` | Start color of dot-matrix heat ramp |
| hero | `#151619` | `#121214` | Hero balance card |
| dock | `#151619` | `#121214` | Floating dock (dark in both modes) |
| dockLine | `#2A2C33` | `#121214` | Dock border |
| track | `#0B0B0D` | `#121214` | Slide-to-settle track (dark in both modes) |
| signal | `#F2542D` | `#F2542D` | Primary actions, active tab, latch thumb, needle, peaks |
| signalInk | `#F2542D` | `#B83C1B` | Orange **text** (light uses the darker shade for contrast) |
| onSignal | `#121214` | `#121214` | Text and icons on orange (never white) |
| signalWash | `#F2542D` @12% | `#F2542D` @10% | Due pill background |

Fixed colors on the dark hero, dock and track in both modes: text `#F2F1EC`, muted `#9C9A92`, inner hairline `#2A2B30`, inflow `#8FC1A0`, outflow `#E5906F`.

Row tints: inflow at 6% alpha, outflow at 4.5% (light: 5% and 3.5%).

**Accent discipline:** `signal` only on primary buttons, the active dock disc, latch thumbs, the dial needle and set-point tick, rocker LEDs, the selected chart column, and the Quick Log quick action. Never on money amounts.

### 1.2 Type (`NeoType.kt`)
Fonts (OFL, from Google Fonts, add to `res/font`): **Geist** 300/400/500/600/700, **Geist Mono** 400/500, **Doto** 700/900.
Every numeric style uses `fontFeatureSettings = "tnum"`.

| Style | Font | Size/weight | Letter spacing |
|---|---|---|---|
| display | Geist | 48sp / 700 | -0.035em |
| title | Geist | 28sp / 700, second word 300 | -0.02em |
| section | Geist | 18sp / 700, second word 300 | -0.01em |
| body | Geist | 15sp / 400–500 | 0 |
| caption | Geist | 12sp / 400 | 0 |
| label | Geist Mono | 11sp / 500, UPPERCASE | +0.14em |
| dotNumeral | Doto | 18–46sp / 900 | 0 (percentages, due-day, countdown) |

Mixed-weight headings: `buildAnnotatedString`, e.g. "Good **evening**" where "evening" is weight 300.

### 1.3 Shape, space, stroke
- Spacing: 4, 8, 12, 16, 20, 24, 32, 48. Screen side padding is 20dp.
- Radius: badge 6, field 12, list row 18, card 24, hero 28, squircle action 24 (72dp box), pill = `CircleShape`.
- Every surface has a `1.dp` hairline border. **No elevation, no drop shadows.**
- Minimum touch target is 48dp.

### 1.4 Motion and haptics (use the existing `AppHaptics`)
| Interaction | Haptic | Motion |
|---|---|---|
| Dial passes a detent | `tick` | Needle follows the finger, no easing |
| Vernier passes a day | `tick` | Snap on release, `tween(300, FastOutSlowIn)` |
| Rocker toggle | `tick` | Knob `tween(180)` |
| Buttons, dock, quick actions | `click` | none |
| Latch released past 88% | `success` | Spring back or snap: `spring(dampingRatio = 0.75f, stiffness = 500f)` |
| Delete preview card, parse error | `warning` | none |

Provide `NeoTheme(darkTheme: Boolean) { }` exposing `LocalNeoColors` and `LocalNeoType`. Dark/light follows the existing app theme setting.

---

## 2. Components: `shared/ui/core/.../neo/components/`

Each component is stateless (state hoisted) and has `@Preview`s for dark and light.

1. **`StepAmount(amount: BigDecimal, size, color, signed, veiled)`**
   - Formats with `en-IN` grouping and splits the whole part from the decimals.
   - Decimals are 50% size, weight 500, `muted` color.
   - When `veiled`, it renders N rounded squares instead of digits: 7 for the hero, 5 in rows. Square size ≈ 0.28× font size, 2–4dp radius. It keeps the same height so the layout doesn't jump.
2. **`PrivacyVeil`**
   - Use the existing `SharedPrefs.HIDE_CURRENT_BALANCE`, exposed through a `LocalPrivacyVeil` CompositionLocal.
   - The eye button sits on the hero card (44dp circle, inner hairline). In the veiled state the icon switches to eye-off in `signal`.
   - Every `StepAmount` reads the CompositionLocal.
3. **`AnalogDialSelector(value, range, step, spent?, onValueChange, mode)`** (Canvas)
   - The arc runs 270°, from −135° to +135° with 0° at the top.
   - Ticks run from r=119 to r=130 on a 300-unit square; majors start at r=112; the set-point tick starts at r=104 and is 3 units wide in `signal`.
   - Tick colors: values ≤ spent use a heat ramp from `sageDot` to `signal`, starting at 45% of the cap; values ≤ the set point use `text`; the rest use `faint`.
   - Major labels in Geist Mono 10 sit at r=97.
   - The knob is a disc of r=84 in `surface2` with 60 knurl lines (r 76–82) that rotate with the value. The needle is a 4-unit `signal` line from r=52 to r=70.
   - Drag uses `pointerInput` + `atan2(dx, -dy)`, clamped to ±135°, snapping to `step` with a `tick` haptic on every change.
   - −/+ 48dp buttons at the bottom corners give accessible fine-tuning. Add `semantics { progressBarRangeInfo; setProgress }`.
   - Cap mode: 10,000–1,00,000, step 1,000, center readout "₹40,000" in Geist 28/700 with the label "SAFE CAP / MONTH". Due-day mode: 1–31, step 1, readout in Doto 46 ("06").
   - While dragging, the readout color is `signalInk`.
4. **`SlideToSettle(label, onSettled, enabled)`**
   - Track: 64dp tall pill in `track` with a `dockLine` border.
   - Thumb: 52dp `signal` circle, 6dp inset, showing a ">>>" icon in `onSignal`.
   - A 18%-orange trail follows the thumb. The label (`#F2F1EC`, 14/600) fades as `1 - x/(max*0.7)`.
   - Releasing past 88% of travel snaps to the end, plays `success` and calls `onSettled`. Otherwise it springs back.
   - Accessibility: semantics `onClick` / Enter also confirms.
5. **`RockerSwitch(checked, onCheckedChange)`**
   - 62×34 pill: `field` fill, `hairline` border.
   - Knob: 30×26 pill (dark `#2A2C32` / light `#FFFFFF`, 1dp border) with two 1×10dp vertical grooves. It sits at x=3 when off and x=29 when on.
   - A 6dp LED on the free side is `signal` when on and `dotOff` when off. The track color never changes.
   - Use `Modifier.toggleable(role = Role.Switch)`.
6. **`DotMatrixBar(fraction, columns = 30–32, rows = 2–3)`**
   - 6dp circles with 4dp gaps.
   - Column `c` is lit when `c < round(fraction * columns)`. Lit color = `lerp(sageDot, signal, ((c/columns) - 0.45) / 0.4)`, clamped to 0..1. Unlit = `dotOff`.
7. **`DotMatrixColumns(values, unit, selectedIndex, onSelect)`**
   - Each column has 15 rows of 6dp dots with 3dp gaps. Lit count = `ceil(value/unit)`, max 15.
   - Selected column = `signal`; others = dark `#C9C8C2` / light `#3A3B40`; unlit = `dotOff`.
   - Day mode: 1 dot per row, unit ₹500. Week mode: 4 dots per row, unit ₹1,000.
8. **`VernierScrubber(position: Float, count, spacingDp = 28 (week 70), onPositionChange)`**
   - Strip offset is `center - position*spacing`.
   - Major tick 22dp, minor ticks 10dp (3 between days, 9 between weeks), labels in Geist Mono 10 below.
   - The fixed center needle is a 2dp `signal` line plus a small triangle. 70dp fades at both edges.
   - Drag is continuous, snaps to the nearest index on release, and plays a `tick` whenever `round(position)` changes. Arrow keys step.
9. **`PillDock(selected, onSelect)`**
   - Floating, centered, 22dp above the bottom. 7dp padding, `dock` color, `dockLine` border.
   - Four 52dp slots: Home, Cards, People, Reports.
   - Active slot: `signal` circle with an `onSignal` icon. Inactive icons are `#9C9A92`.
   - A gradient scrim (canvas at 0 → 92% alpha) sits behind it, 130dp tall.
10. **`CardDeck(cards, selected, onSelect)`**
    - Cards are 350×220dp, radius 22. Front card at y=48, then y=24 at scale 0.95, then y=0 at scale 0.9. Animate with `tween(380)`.
    - Faces: obsidian `linear(#1F2024 → #131417 → #0E0F11)`, titanium `linear(#CFCCC3 → #ECEAE4 → #C2BFB5)`, graphite `linear(#3A3C42 → #26282D)`. Each has a 1dp edge and a 1dp top highlight.
    - Each card shows the name in mono uppercase, a 22×6 orange latch notch, a chip outline, "•• 4821" and the limit.
11. Small parts:
    - `SquircleAction`: 72dp, radius 24, primary = `signal` fill.
    - `DuePill`: Doto number + "days left" on `signalWash`.
    - `BalanceChip`: before (outlined) → after (tinted).
    - `TypeBadge`: mono 10, 6dp radius, outlined.
    - `SegmentedPill`.

---

## 3. Screens

| Screen | Module | Key content |
|---|---|---|
| Home | `feature/home` | Header (mono date + mixed-weight greeting), hero `StepAmount` + eye + in/out, 4 `SquircleAction`s (Quick Log (formerly AI Paste) in orange → `AiPasteScreen`, Expense, Splits → `PeopleScreen`, Cards), card guardrail card (`DotMatrixBar` 30×3, `DuePill`, "₹X left · ₹Y/day for N days"), two-tile owed / owe summary from `PeopleLedger`, tinted transaction rows, `PillDock`. |
| Cards | **new** `feature/cards` | `CardDeck`, statement card (amount, min due 5%, `DuePill`, utilization `DotMatrixBar` 32×2 + Doto %), guardrail card (`SegmentedPill` cap/due + `AnalogDialSelector` + 3-cell stats: spent / left / per day), 2 `RockerSwitch` rows, `SlideToSettle` "Slide to pay ₹X bill". |
| People | `feature/loans/people` (exists) | Bento: tall dark hero "Owed to you" + "You owe" + "Net" with a 12-dot ratio. "Show settled (N)" `RockerSwitch`. Expandable person cards: total / paid / remaining, 24-dot repaid bar + Doto %, history rows, `SlideToSettle` "Slide to settle ₹X with Name" (records the repayment with the existing LoanDetails logic), "All square" state with Undo. |
| Quick Log (was AI Paste) | `feature/import-data/aiimport` (exists) | 3-step indicator, Copy AI Prompt (orange, 56dp) → "Prompt copied" state, collapsible customizer (existing `AiPromptSettings`), paste box, preview cards restyled (`TypeBadge`, 44dp fields, 2-column grids, friend rows, read-only "Your share", issues in `outflow`), "Balances with people" `BalanceChip` rows, bottom "Save all N" + "N ledger entries · saved together or not at all". **Restyle only: keep `AiPasteViewModel` as is.** |
| Reports | `feature/reports` | D/W `SegmentedPill`, dark readout card (date, `StepAmount`, balance after, vs average %, prev/next), `DotMatrixColumns`, `VernierScrubber` wired to the same selected index, 3-cell summary, category rows with 34-dot bars. |

Replace `MainBottomBar` with `PillDock`. Screens pushed on top (Quick Log, details) don't show the dock.

---

## 4. Data gap: credit cards (decide before Phase 4)

`ARCHITECTURE.md` has **no credit-card entity**. The Cards screen needs, per card account: limit, statement amount, due day, safe cap and reminder flags.
Recommended: a new Room entity `credit_card_settings` (`accountId` PK → accounts, `limit`, `safeCap`, `dueDay`, `statementDay`, `remindDaysBefore`, `capNudgeAt`), with migration **130 → 131**, a DAO, a repository, and inclusion in the JSON backup.
"Spent this cycle" = expenses on that account between statement days (a new query). Treat this as its own phase and get approval before changing the schema.

---

## 5. Accessibility
- Text contrast ≥ 4.5:1, using the token pairs above. Orange text on light is always `signalInk`.
- Content descriptions on every icon-only button.
- Dial, scrubber and latch all have non-drag alternatives (buttons / keys / click).
- Privacy veil: veiled amounts announce "Amount hidden".

## 6. Phases and checks
1. Tokens + fonts + `NeoTheme` + previews. Run `./gradlew :shared:ui:core:assembleDebug detekt`.
2. Components 1–11 with previews and unit tests for the pure math: amount split, dial angle↔value, dot heat ramp, vernier snapping.
3. Restyle Home, People, Quick Log, Reports, plus `PillDock`. Run `./gradlew testDebugUnitTest detekt`, then check by hand on a device in both modes.
4. Credit-card data (section 4) + the Cards screen.
5. Wire haptics (section 1.4) and verify on a real device.
