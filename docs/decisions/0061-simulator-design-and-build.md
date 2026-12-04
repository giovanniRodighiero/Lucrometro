# 0061: Simulator design and build choices (M6)

Status: accepted (2026-12-04), settles what 0060 left to the design

## Context
The M6 frames (Doop page "M6 · Simulator explorations", nine frames) were drawn on 2026-11-29 and signed off by the
owner on 2026-12-04. Doop and the build run on the same machine, so the screen was built from the live frames, without
a snapshot first.

## Decision
- **Entry**: a "Simulator" row under the total card, private only; also under the empty card when there are no trades.
- **Screen**, top to bottom: result card (final value, put-in vs growth bar, both amounts and shares, the "before
  taxes" note), the start and yearly-addition fields, growth slider with the preset chips and source line, years
  slider, then one row per year.
- **Ranges**: growth 0 to 15% (no negative years), 1 to 40 years (default 20), each amount up to 100,000,000. The
  pencil next to growth or years opens a dialog to type an exact value. Dragging growth moves in tenths.
- **Math**: a twelfth of the yearly addition at the end of each month, compounding at the monthly equivalent of the
  yearly growth. Total put in = start + yearly addition × years. Amounts are shown in whole euros.
- **States**: a field over the limit shows dashes and no list; nothing put in shows zeros and a hint.
- The pre-fill is taken once, when the screen opens; "Portfolio today" disappears once it is edited. Nothing is saved:
  leaving the screen resets the inputs.

## Consequences
- The amount fields accept digits and one decimal mark; thousands separators are added on screen only. An empty field
  shows a "0" hint instead of holding a 0 (the frames draw it as text), so typing never lands beside it.
- The dialogs open with the old value selected; a typed growth is rounded to the two decimals shown.
- The preset chips wrap onto two rows on a phone, as drawn.
- Known: at 200% font the "Added a year (EUR)" label wraps over its field's top edge.
- The Doop snapshot in `docs/design/doop/` does not hold the M6 frames yet.
