# Build 0.4.1

One honest thing, no new behaviour: the app no longer pretends to handle the wheel.

`ui/WheelKey.kt` and its scancode table are gone, home and weight no longer override `onKeyDown` /
`onKeyUp`, and the notches counters went with them. Three on-screen hints that said `WHEEL` now name the
tap that actually does the work — home's water line reads `TAP SETS · HOLD FOR CUSTOM`, the weight hint
`TAP THE VALUE TO TYPE · THE MARKS STEP 0.1 <unit>`.

`ui/KeyActionsTest.kt` now fails the build if `KeyEvent`, `onKeyDown`, `onKeyUp`, `WheelKey` or
`WHEEL_` reappears anywhere in the tool.

313 tests pass; the SDK trees are still byte-identical to upstream v0.4.2; the release builds with
Light's own command and flags.
