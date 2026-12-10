# Home and diary visual pass

## Why

The first runnable build proved the data path but the home panel reads as a text document: a
permanent right-hand scroll bar eats 30 dp, micronutrients sit above water and fasting, the
label says "MICROS", and nothing on the panel uses the 15 dp grid's width or any glyph.

Owner feedback (verbatim intent): drop the scroll bars, call them micronutrients, put
micronutrients below water and fasting, use icons, fill the width, make the two sides even,
stop being so text based, show a fast timer, graphs, water logging, and make the diary look
like a diary.

## What changes

- In-tree SDK: `LightScrollBarPosition` gains `None` so a panel can scroll without chrome.
- Home: symmetric 1-unit gutters, full width, new section order, icons, and quantitative
  visuals (remaining-calorie bar, macro proportion bar, water blocks, fasting indicator,
  7-day sparkline).
- Diary: meal rows gain icons and a thin macro bar; no scroll bar; same gutters.
- Naming: `MICRONUTRIENTS`, never `MICROS`.

## Impact

- Affected capability: `home-visual-language` (new).
- Code: `tool/src/main/kotlin/dev/loosewire/lightfare/ui/{HomeScreen,DiaryScreen,Common,Format}.kt`,
  new `ui/Glyphs.kt`, `sdk/ui/src/main/kotlin/com/thelightphone/sdk/ui/LightScrollView.kt`.
- No data-model change, no new dependency, no network.
