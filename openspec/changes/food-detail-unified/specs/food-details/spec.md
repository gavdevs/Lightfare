# food-details specification (delta, food-detail-unified)

## ADDED Requirements

<!-- The one-food-screen requirements moved to change `food-screen-unified`: G3 is its own card and
     is not implemented in this change. -->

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
food screen SHALL carry a second increment or decrement control: the band is the only one. The weight
screen's own `-`/`+` text stepper is older than this change, is out of scope here, and is recorded in
`food-screen-unified` as an open question.

#### Scenario: nudging

- **WHEN** `−` or `+` is tapped
- **THEN** the amount moves one step of the current unit
- **AND** the touch target is at least two grid units per side

