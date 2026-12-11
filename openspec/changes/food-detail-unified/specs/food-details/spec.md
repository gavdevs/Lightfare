# food-details specification (delta, food-detail-unified)

## ADDED Requirements

### Requirement: One food screen serves viewing, editing and adding

There SHALL be exactly one food screen, and a food picked from search and a food already logged in a
meal SHALL render the same layout, in the same order, at the same spacing: name, kicker, energy line,
macro line, amount control, unit control, per-100 g table, source line.

#### Scenario: the same layout twice

- **WHEN** a food is added from search and the same entry is later opened from the diary
- **THEN** both render that one layout at the same geometry
- **AND** no second rendering path or layout branch reproduces the food panel

### Requirement: Only the kicker and the footer differ between the two uses

The two uses SHALL differ in exactly two places: the kicker's text, and the footer's action — an add
action when the food is being added, trash plus save when an existing entry is open.

#### Scenario: adding a food

- **WHEN** a food is chosen from search
- **THEN** the food screen opens with that food's name, energy, macros and per-100 g table
- **AND** the footer carries the add action

#### Scenario: opening a logged entry

- **WHEN** a logged entry is opened from the diary
- **THEN** the same layout appears with that entry's amount and unit
- **AND** the footer carries trash and save

### Requirement: The amount control is built from equal drawn marks

The `−` and `+` control SHALL be drawn as geometry, not as text glyphs, and each SHALL be the same
length and the same stroke width, so neither is visually larger than the other.

#### Scenario: reading the marks

- **WHEN** the amount control is drawn
- **THEN** the minus and the plus have identical length and identical stroke width
- **AND** the plus is not larger than the minus

### Requirement: The band between the marks is the typing target

Tapping anywhere in the region between the two marks — including above, below and beside the number —
SHALL open the number editor. The number SHALL be centred in that region with at least one grid unit
of clearance from each mark.

#### Scenario: tapping the amount

- **WHEN** any point in the band between the two marks is tapped
- **THEN** the number editor opens with the current amount
- **AND** a submitted value replaces the amount in the current unit

### Requirement: Each mark is large enough to hit

Each mark SHALL have a touch target of at least two grid units per side, at the panel's gutters. No
other increment or decrement control SHALL exist anywhere in the app.

#### Scenario: nudging

- **WHEN** `−` or `+` is tapped
- **THEN** the amount moves one step of the current unit
- **AND** the touch target is at least two grid units per side

