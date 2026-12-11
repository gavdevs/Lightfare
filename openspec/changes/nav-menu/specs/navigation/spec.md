## ADDED Requirements

### Requirement: A panel ends in content, never in navigation

No panel MUST draw a persistent navigation row. The bottom of a panel MUST be either its scrolling
content or an action row the panel owns, and that row MUST NOT contain a destination. The logged
item's trash/check row and the weight screen's CANCEL/SAVE row are action rows and remain.

#### Scenario: Home has no bar

- **WHEN** the home panel is rendered
- **THEN** the content reaches the bottom of the panel
- **AND** no glyph row sits under it

#### Scenario: Action rows survive

- **WHEN** a logged item is opened for editing
- **THEN** delete and save are drawn at the bottom
- **AND** neither of them opens another panel

### Requirement: The ellipsis in the top bar opens the menu

Every destination panel MUST carry `LightIcons.ELLIPSES` in the top bar's right slot, inside a
3-unit top bar, at the back control's size, with the spoken name `Menu`. Selecting it MUST open the
menu panel. No panel may carry a second menu control. The picker, which is a modal that returns a
value, and the menu itself are not destinations and carry no ellipsis.

#### Scenario: Same corner everywhere

- **WHEN** the user moves between home, diary, settings and the fasting page
- **THEN** the ellipsis is at the identical position and size each time

#### Scenario: The ellipsis opens the menu

- **WHEN** the user selects the ellipsis on the diary
- **THEN** the menu is shown

### Requirement: The menu is one row per destination

The menu MUST list exactly these destinations in this order: `TODAY`, `DIARY`, `LOG FOOD`,
`FASTING`, `SEARCH FOODS`, `SETTINGS`. Each row MUST be 3 grid units tall, carry one mark and one
word, and be separated by a hairline. A mark is an SDK glyph, except `LOG FOOD`, which carries the
app's own circled plus so the row and the floating control read as the same thing. The menu MUST NOT
scroll while all six rows fit.

#### Scenario: Every destination is reachable

- **WHEN** the menu is shown
- **THEN** all six rows are visible without scrolling

#### Scenario: A row opens its panel

- **WHEN** the user selects `FASTING`
- **THEN** the fasting panel is shown

### Requirement: The menu marks where you are

The row matching the panel the menu was opened from MUST read in the secondary ink — both its mark
and its word — and MUST NOT navigate when selected. A row whose feature is switched off MUST read the
same way. All other rows MUST read in the primary ink.

#### Scenario: Standing on the diary

- **WHEN** the menu is opened from the diary
- **THEN** the `DIARY` row reads light
- **AND** selecting it leaves the menu as it is

### Requirement: A menu row is a destination, not a layer

Selecting a row MUST open that panel standing on the menu and nothing else: one back step returns to
the menu, no trail of earlier panels sits behind it, and the panel's own ellipsis MUST land on the
menu rather than stack a second one.

#### Scenario: Back returns to the menu

- **WHEN** the user opens the menu from home and selects `DIARY`, then presses back once
- **THEN** the menu is shown, not home

### Requirement: Quick add floats on the centre line

The circled plus MUST be drawn once, centred horizontally, on every panel that logs: home, diary,
settings, fasting, the food search and its results, water and weight. It MUST NOT be drawn on the
menu, in the add flow itself, or on the logged item's editor, which own that space.

#### Scenario: One plus, centred

- **WHEN** home is rendered
- **THEN** one circled plus is drawn on the panel's centre line
- **AND** nothing else is drawn at the bottom of the panel

#### Scenario: Not on the menu

- **WHEN** the menu is rendered
- **THEN** no circled plus is drawn

### Requirement: Nothing passes under the plus

Each panel carrying the plus MUST reserve 2 grid units of bottom padding for it, so that at the end
of the scroll the last row of content clears the control. The plus's touch target MUST be 3 grid
units square and its ring 1.5 units, with the whole ring inside the reserved 2 units, and the reserve
MUST be the only space it takes.

#### Scenario: Scrolled to the end

- **WHEN** the diary is scrolled to its last row
- **THEN** no text or value sits under the circled plus

#### Scenario: The reserve is not a bar

- **WHEN** any panel carrying the plus is measured
- **THEN** the reserved strip contains the control and nothing else

### Requirement: Back keeps its corner

Back MUST stay in the top bar's left slot at its existing size, with the spoken name `Back`, and a
panel MUST NOT gain a second back control now that the footer is gone.

#### Scenario: One back

- **WHEN** the diary is rendered
- **THEN** exactly one back control is drawn, at the top left

### Requirement: Icon controls keep a spoken name

Every icon-only control MUST carry a content description naming its action — `Back`, `Menu`,
`Add food` — so tests and accessibility can identify it without pixels.

#### Scenario: Described controls

- **WHEN** the top bar and the floating plus are rendered
- **THEN** each exposes a content description naming its action
