# Tasks: home macro bars

## 1. Primitives

- [ ] 1.1 `Rail(heightUnits, fill, goalTick)` in `ui/Common.kt`: track + fill + tick, inset from
      text edges, used by calories and net carbs.
- [ ] 1.2 `Shade(index)` ladder: three distinct shades between the content colour and the field so
      protein/carbs/fat are separable in monochrome.

## 2. Calories

- [ ] 2.1 Rail replaces the current line; ≥ 1 unit tall, ≥ 2 units of air above and below.
- [ ] 2.2 Goal tick at the target; fill = consumed fraction.
- [ ] 2.3 `1,995 IN · OF 2,387 KCAL` stays but is visually subordinate to the rail.

## 3. Macros

- [ ] 3.1 Leading marker per row in its segment shade; segment percentage in the bar.
- [ ] 3.2 No-data day draws no bar and no percentages.
- [ ] 3.3 ≥ 2 grid units between the bar and the net-carb line.

## 4. Net carbs

- [ ] 4.1 Gauge against the effective ceiling (custom override or preset), ceiling marked,
      `OVER`/`UNDER` stated.
- [ ] 4.2 Hidden when no ceiling applies.

## 5. Verification

- [ ] 5.1 Unit tests: shade mapping is stable, percentage maths sums to 100, gauge fraction clamps
      at 1 and reports over, no-ceiling case renders nothing.
- [ ] 5.2 Gates: `:tool:testDebugUnitTest`, `:tool:assembleDebug`,
      `:tool:lightSdkValidateDependencies`, `openspec validate --strict`.
- [ ] 5.3 Device: confirm the rail no longer reads as a divider, each row's marker matches a
      segment, and the keto gauge shows 33 g over 30 g.
