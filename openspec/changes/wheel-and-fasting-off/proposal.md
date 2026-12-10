# wheel-and-fasting-off

## Why

Two things the owner hit by using the app:

- *"If a user turns fast off, we should remove the icon from the bottom bar because they won't want to go
  into that."* The fasting slot is drawn whether fasting is enabled or not, so a disabled feature keeps a
  door to a page that has nothing to do.
- *"I don't like the wheel. Turning the wheel adds water… I try to sit there and adjust the brightness, and I
  don't realize that it's changing the water."* Home binds the device wheel to water: one detent is a whole
  container, and a held wheel opens the custom amount. The wheel belongs to the system, not to a diary, so
  the app is quietly logging water when the owner means to change the screen.

## What changes

- **The fasting slot follows the setting.** With fasting enabled the footer shows five slots; with it
  disabled the bar shows four and the fasting page is unreachable. Turning fasting back on restores the slot.
- **The wheel does nothing in this app.** No wheel handler on home or anywhere else: no detent adds or
  removes water, no press opens anything. Water changes only through the controls the owner taps — the day's
  water row, its custom amount, and the containers offered there.
- **Water is never changed by accident**: a change requires a tap on a control that says what it does.
