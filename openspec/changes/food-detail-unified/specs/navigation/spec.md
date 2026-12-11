# navigation specification (delta, food-detail-unified)

## ADDED Requirements

### Requirement: The picker is spaced labels, not a form

The picker panel SHALL draw one option per row with no rule, divider or hairline between rows and no
leading bullet. Each row SHALL be at least three grid units tall, and its label SHALL use the type size
the quick add panel uses for its rows, centred horizontally.

The list SHALL begin at least one grid unit below the top bar, so the page reads as a stand-alone
list rather than a form under a heading.

#### Scenario: opening the picker

- **WHEN** any picker opens
- **THEN** no line is drawn between any two options
- **AND** each row is at least three grid units tall with a centred label at quick-add size
- **AND** the first row starts at least one grid unit below the title bar

### Requirement: The selected option carries an unfilled circle

The current option SHALL be marked by an unfilled circle drawn at the trailing edge of its row, at the
glyph size used elsewhere in the app's lists, in the same colour as the selected label. The label of
the selected row SHALL be brighter than the others. No bullet, dot or filled shape SHALL mark it.

#### Scenario: reading the selected option

- **WHEN** the picker opens on a value
- **THEN** that row shows an unfilled circle at its trailing edge
- **AND** its label is the brightest on the page
- **AND** no other row carries a mark

#### Scenario: choosing another option

- **WHEN** a different row is tapped
- **THEN** the circle moves to that row when the picker is next opened
- **AND** the chosen value is the one the caller stores
