# home specification

## ADDED Requirements

### Requirement: Home panel scrolls and never compresses to fit

The home panel SHALL be a scrolling column. No requirement exists for the day to fit a single screen.
Layout SHALL be chosen for legibility first; content that runs past the fold is expected and requires
no bar, badge or shrink-to-fit treatment.

#### Scenario: long day on a small screen

- **WHEN** the day carries twelve tracked micronutrients and a week trend
- **THEN** the panel scrolls to reveal them
- **AND** no scroll bar is drawn
- **AND** no section reduces its type or spacing to avoid the fold

### Requirement: Home type has a legible floor

Numbers on the home panel SHALL use the `Heading` variant. Row labels and their values SHALL use
`Detail`. Helper lines SHALL use `Detail` lightened. The `Superfine` variant SHALL NOT appear on the
home panel.

#### Scenario: reading the remaining calories

- **WHEN** the panel draws the remaining-kcal block
- **THEN** the number is `Heading`
- **AND** its caption is `Detail` lightened
- **AND** neither is smaller than the diary's row text

### Requirement: Macro rows are vertical

Protein, carbohydrate and fat SHALL each occupy their own row, in the order protein, carbohydrate,
fat. A row SHALL show the macro's shade marker, its label, `amount / target` and its percentage of
daily energy. The segmented energy bar SHALL remain below the rows and keep its percentage labels.

#### Scenario: all three macros known

- **WHEN** the day has protein, carbohydrate and fat totals
- **THEN** three stacked rows are drawn, each with marker, label, `amount / target` and percentage
- **AND** the segmented bar and its percentages are drawn below the last row
- **AND** the markers' shades match the bar segments in the same order

#### Scenario: one macro unknown

- **WHEN** any macro total is null
- **THEN** that row's amount reads unknown
- **AND** the rows keep full size rather than shrinking to fit text

### Requirement: Water section explains its own numbers

The water section SHALL show the day's total and goal, one glyph per container, a line naming the
container size and how many containers that count represents, and a hint for setting an exact amount.
A glyph SHALL be tappable to set the total to that container count. The container size SHALL be
described in the unit system in force, with millilitres shown for a custom container.

#### Scenario: custom container

- **WHEN** the container is 250 ml and the goal is 84.5 fl oz
- **THEN** the section states the container size and the container count explicitly
- **AND** glyphs are labelled by container number and the volume that container reaches
- **AND** tapping the fourth glyph sets the total to four containers

### Requirement: Fasting is a card with its alarm and window in place

The fasting section SHALL show the elapsed or remaining time at `Heading` size, the window in force,
an alarm control that is visible in the card, and the start or end action as a row. The window SHALL be
editable from the card without navigating to Settings.

#### Scenario: fasting idle

- **WHEN** no fast is running
- **THEN** the card shows the preset window, an alarm control and a start action
- **AND** tapping the window opens a window editor in place

#### Scenario: fasting active

- **WHEN** a fast is running
- **THEN** the card shows remaining time and the window
- **AND** the alarm control reflects whether the window alert is set
- **AND** the end action is a row, not a caption

### Requirement: Navigation glyphs come from the SDK

Footer controls SHALL use `LightIcons` exclusively. A shape that `LightIcons` does not provide SHALL
NOT be hand-drawn for navigation. The home slot SHALL be removed; back pops panel history and exits the
tool at root.

#### Scenario: footer on a sub-panel

- **WHEN** a sub-panel is open
- **THEN** the left slot shows `LightIcons.BACK`
- **AND** the centre and right slots use SDK glyphs on the same stroke weight

#### Scenario: footer at root

- **WHEN** the home panel is showing
- **THEN** the left slot is empty
- **AND** no custom house shape is drawn anywhere

### Requirement: Footer and page top take less vertical space

Footer glyph boxes SHALL be smaller than the current size while keeping the same stroke weight, so the
bar's height comes down. The home title block SHALL use a reduced top inset.

#### Scenario: footer height

- **WHEN** any panel draws its footer
- **THEN** each glyph is drawn in a smaller box than before
- **AND** stroke weight is unchanged, so the icons still read at the same line weight
- **AND** the bar's total height is smaller than before

#### Scenario: top of the home panel

- **WHEN** the home panel opens
- **THEN** the title block sits closer to the top edge than before
- **AND** the first section header is not pushed down by the title's padding

