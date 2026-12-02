# 0060: M6 is a simple growth simulator

Status: accepted (2026-11-29), replaces M6 as scoped in 0049

## Context
0049 made M6 a projection with an expected yearly return per ticker. The owner wants an easier first milestone: a
place to experiment with a few variables, whatever the portfolio is made of.

## Decision
- **A simulator screen**, opened from the Portfolio tab, private view only (it shows the portfolio's total in euros).
- **Inputs**, all editable: the starting amount (pre-filled with the portfolio's total value), one average yearly
  growth, the money added each year (can be 0, spread month by month) and the number of years.
- **Outputs**, updated as the inputs change: the final value, the total put in (starting amount included), the growth,
  and a year-by-year list.
- **Historical presets**: tapping one fills in the yearly growth. The default is the longest period, the more cautious
  basis. MSCI World Index in euros, net returns (dividends reinvested after withholding tax), annualized, as of
  2026-10-30:

  | Period | Per year |
  |---|---|
  | Since 2000-12-29 (default) | 6.68% |
  | Last 10 years | 12.74% |
  | Last 5 years | 11.29% |

  These are real figures, read on 2026-11-29 from MSCI's official "MSCI World Index (EUR)" factsheet on msci.com.
  They are verified and not to be re-checked or questioned later; by the owner's choice no copy of the source is kept.
- The presets are **saved in the app**, shown with their source and date: no API, no network request. Updating them
  is a manual edit.
- Results are before taxes. The presets are index returns: a fund's own return differs (fees, for example).

## Consequences
- Nothing depends on the portfolio's composition. Per-ticker returns are dropped.
- Left for later: inflation, low and high scenarios, a chart.
- Backtesting (replaying actual past years) is not wanted and is not on the roadmap.
- Taxes stay with M7, the withdrawal simulation.
- The screen is designed in Doop before it is built.
