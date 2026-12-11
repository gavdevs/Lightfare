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

### Requirement: The selection mark sits beside its label

The current option SHALL be marked by an unfilled circle sitting immediately after its label, in the
same row and on the same baseline, no more than a third of a grid unit from the label's last glyph. It
SHALL NOT sit at the trailing edge of the row.

#### Scenario: where the mark is drawn

- **WHEN** the picker opens on a value
- **THEN** that row's label is followed immediately by an unfilled circle
- **AND** nothing is drawn at the row's trailing edge

### Requirement: The selection mark is small

The mark SHALL be clearly smaller than the app's navigation glyphs — punctuation beside the word, not
an icon. The selected row's label SHALL be brighter than the others, and no bullet, dot or filled
shape SHALL mark it.

#### Scenario: reading the selected option

- **WHEN** the picker opens on a value
- **THEN** that row's label is followed immediately by a small unfilled circle
- **AND** the circle is smaller than any navigation glyph in the app
- **AND** no other row carries a mark
- **AND** nothing is drawn at the row's trailing edge

#### Scenario: choosing another option

- **WHEN** a different row is tapped
- **THEN** the circle moves to that row when the picker is next opened
- **AND** the chosen value is the one the caller stores
