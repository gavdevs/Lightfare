# nav-menu

## Why

The footer is a five-door Android tab bar on a phone that has no persistent navigation anywhere
else: 3 grid units of a 31-unit screen — **45.7 dp of 472, every panel, 9.7% of the glass**. It also
ranks wrongly: `SETTINGS`, opened monthly, is drawn at exactly the same weight as the circled plus,
used five to ten times a day. Owner, 2026-12-11:

> *"Let's get rid of the bottom nav bar and do a menu bar… like a typical Android phone, you'd click
> on a three-dot thing as the menu, and then it would come up with a drawer. In this case… emulate the
> Lightphone home screen… with the menu options, and add icons next to them."*
> *"I kind of like the floating idea, but let's maybe put it in the middle."*

## What changes

- **No panel ends in a navigation row.** The five doors are gone from home, diary, add, settings,
  fasting, copy, water, weight and height.
- **The ellipsis in the top bar opens a menu**, in the same right-hand slot on every panel. It's the
  SDK's own `LightIcons.ELLIPSES`, so nothing new is drawn.
- **The menu is a panel, not a drawer**: full screen, one row per destination, glyph then word, a
  hairline between rows, the row you're standing on reading light and inert. It is the LightOS home
  idiom, and as a panel it inherits the existing stack, back and history for free.
- **Quick add stays, floating on the centre line.** The circled plus keeps its one press on every
  panel that logs; the panel reserves 2 units at the bottom so no content ever passes under it.
- **Action rows are not navigation and stay**: the logged item keeps trash/check, the weight screen
  keeps CANCEL/SAVE.

## Out of scope

- No change to what any destination shows, to the add flow, or to the diary.
- No SDK change: `sdk/`, `plugin/`, `lint-rules/` and `builder/` stay byte-identical to v0.4.2.
- No `versionCode` bump, no capability, no new dependency.
- The wheel and hardware keys are their own change (`no-key-actions`), not this one.

## Impact

`tool/src/main/kotlin/…/ui/Footer.kt` loses its navigation half and keeps `Panel`, `PanelHistory`,
`openPanel` and the item action row. One new screen, `ui/MenuScreen.kt`. `PanelTopBar` gains the
ellipsis. Every panel's `Footer(panel = …)` call site is deleted. The nav contract's two unit tests
become a menu-row contract test. Nothing in `data/` or `domain/` moves.

## Acceptance, on the phone

1. Home shows the ellipsis at the top right and one circled plus on the centre line — no bar.
2. The ellipsis opens the menu; `DIARY` opens the diary; back returns to the menu, not to home.
3. With the diary scrolled to its end, no row sits under the plus.
4. The logged item still offers delete and save at the bottom.
