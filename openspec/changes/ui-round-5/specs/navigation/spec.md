# navigation specification (delta, ui-round-5)

## ADDED Requirements

### Requirement: The footer is fixed and carries five slots

The footer SHALL carry exactly five slots on every panel, left to right: **home**, **diary**, **quick
add**, **fasting**, **settings**. It SHALL NOT change with the panel, apart from the single exception in
*Only the logged item changes its slots*.

Glyph size SHALL stay at the current control size (1.5 grid units) and the bar SHALL stay three grid units
tall; a fifth slot makes the slots narrower, it does not shrink the glyphs or grow the bar.

#### Scenario: standing on any panel

- **WHEN** any panel is open — home, diary, fasting, quick add, food search, settings, water, weight, height
- **THEN** the footer shows the same five glyphs in the same five positions
- **AND** every glyph measures 1.5 grid units and the bar three grid units
- **AND** tapping a slot opens that panel as a root-level destination, not as a stacked panel

#### Scenario: home is a destination

- **WHEN** the home slot is tapped from any panel
- **THEN** the home panel is shown with its history cleared
- **AND** no back control is drawn on home

### Requirement: Back is a top-left control

Every panel above home SHALL draw a back control in the top-left of its top bar, and SHALL NOT draw a back
slot in the footer. The top bar keeps its title from the panel. Home's top bar is title-only: no back
control, and no control at the right either, because the footer carries settings on every panel and a
second gear on home duplicates it.

`Back` at top-left SHALL pop one level of the panel history, exactly as the footer's back slot did.

#### Scenario: leaving a panel

- **WHEN** the diary, fasting, quick add, food search, settings, water, weight or height panel is open
- **THEN** a back control sits at the top-left of the top bar
- **AND** pressing it pops one level
- **AND** the footer still shows the five slots and no back glyph

#### Scenario: no panel repeats a footer control in its top bar

- **WHEN** any panel's top bar is drawn
- **THEN** it carries no control the footer already carries
- **AND** home's top bar shows its title and nothing else

### Requirement: Only the logged item changes its slots

Viewing a food logged in a meal SHALL replace the footer with two slots: **trash** at the left and
**check in a circle** at the right, with the centre empty. No other panel SHALL change the footer.

The trash press SHALL arm the delete and the check press SHALL save and return to the diary. The top-left
back control on this view SHALL act as cancel: it leaves without saving and without deleting.

#### Scenario: opening a logged item

- **WHEN** a food logged in a meal is opened
- **THEN** the footer shows a trash glyph at the left and a check-in-circle glyph at the right
- **AND** nothing is drawn between them
- **AND** the panel itself draws no delete or save control

#### Scenario: cancelling an edit

- **WHEN** the item is open and the top-left back control is pressed
- **THEN** no change is written
- **AND** the diary is shown again

#### Scenario: deleting

- **WHEN** the trash glyph is pressed once
- **THEN** the delete is armed and the state is visible
- **AND** a second press deletes the entry and returns to the diary

### Requirement: The diary has its own slot

The diary slot SHALL open the diary: the day's meals as accordions, each expanding to its entries, each
entry opening its own detail. Food search SHALL NOT be a bar slot; it opens from a meal's add action, the
way it already does.

#### Scenario: tapping the diary slot

- **WHEN** the diary glyph is tapped from any panel
- **THEN** the diary opens on today at root level
- **AND** the meals are listed as accordions
- **AND** no bar slot opens a search field

### Requirement: The diary opens from home

The diary SHALL have no footer slot. It SHALL open from home: the day-and-energy block on home is
tappable and opens today's diary.

#### Scenario: opening the diary from home

- **WHEN** the day-and-energy block on home is tapped
- **THEN** the diary opens on today
- **AND** the footer still shows the five slots

### Requirement: The footer uses SDK icons only

All five footer slots SHALL use the SDK's own icons and nothing drawn locally: `LIGHT_LOGO` for home (the
SDK has no house; the logo is its only mark for the app itself), `LIST` for the diary, `ADD` for quick add,
`ALARM` for fasting, `SETTINGS` for settings. Glyph size stays 1.5 grid units and the bar three grid units.

#### Scenario: reading the bar

- **WHEN** the footer is drawn on any panel
- **THEN** the five slots show the logo, a list, a plus, an alarm and a gear, all from the SDK's icon set
- **AND** the diary slot is a list glyph, not a magnifier

### Requirement: The library's field is full width and its barcode row stands clear

The food search's field SHALL span the content width, gutter to gutter. The barcode action SHALL sit on
its own row below the field, separated by at least one grid unit, and SHALL NOT be drawn inline against
the field's edge.

#### Scenario: opening the library

- **WHEN** the food search opens
- **THEN** the search field spans the full content width
- **AND** the barcode row sits at least one grid unit below it, on its own row
