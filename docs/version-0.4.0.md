# Build 0.4.0

The round where the app stops being a set of screens and becomes one place.

## One food panel
Adding a food from search and opening a food you already logged are the same panel now. Name, the
number, the macros, the amount band, the equivalents, the unit control, per-100 g, source — one
composable, drawn once. Adding shows a plus and a trash-free footer; editing shows save and delete. That
is the whole difference, and a test keeps it that way.

## The footer is gone
Five destinations on a bar became an ellipsis menu on every panel: one tap opens a list of the app's
places, with the current one marked, and the menu hands its rows the panel underneath them so `back`
returns where you were. Quick add sits in the middle of the panel as a single floating ring, and every
screen moved onto the same panel scaffold, so the chrome no longer moves between them.

## One amount band
The band draws its `−` and `+` as marks rather than text glyphs, both the same length and stroke, the
amount between them, and the middle of the band opens the keyboard. Weight uses it too now: there is one
stepper in the app and this is it.

## Type with roles
Six roles — `HERO`, `TITLE`, `ITEM`, `BODY`, `KICKER`, `CAPTION` — over the SDK's own type variants.
Screens name a role, never a variant; a guard keeps the variant names inside one file. Numbers that line
up in columns are set in tabular figures.

## A diary you can host
Settings ▸ `SYNC` only lights up when you type the origin of a server you run yourself, after a
disclosure that names what leaves the phone. The local database stays the truth; the server is a copy.
`docs/self-hosting.md` and `docs/sync-protocol.md` are the contract, and `gavdevs/lightfare-server`
implements them.

## No keys, no wheel
The tool no longer claims wheel or button actions it does not implement; everything is a tap you can
reach with a thumb.

295 tests pass; the release builds with Light's own command and flags, and the SDK trees are still
byte-identical to upstream v0.4.2.
