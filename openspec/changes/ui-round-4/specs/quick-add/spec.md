# quick-add specification (delta, ui-round-4)

## ADDED Requirements

### Requirement: Every quick-add row carries a mark

Every quick-add row that opens something SHALL carry a glyph on its leading edge. The meal rows SHALL
carry the breakfast, lunch, dinner and snacks marks; the weight row SHALL carry the weigh-in mark; the
search field SHALL carry the search mark at its leading edge. The glyph box SHALL be the footer's box and
SHALL use the tool's single glyph stroke. The mark SHALL NOT indent one row's label differently from
another: labels in a group share one left edge.

#### Scenario: meal chooser

- **WHEN** quick add opens on the meal chooser
- **THEN** every meal row and the weight row draws a glyph in the footer's box
- **AND** all five labels begin on one left edge
- **AND** the one suggested meal is named at the row's trailing edge

#### Scenario: search field

- **WHEN** a meal is chosen and the search panel opens
- **THEN** the field keeps its position and full-width rule
- **AND** the search glyph sits at the field's leading edge
- **AND** the label, value and rule share one left edge

### Requirement: The weight entry takes a value in the unit in force

Quick add SHALL offer a `WEIGHT` row after the meals. Tapping it SHALL open an entry for today in the unit
system in force: `lb` for imperial, `kg` for metric. The hardware wheel SHALL step the value by a tenth of
that unit, and the value SHALL accept typed input. A typed value that is not a number, carries a sign, or
falls outside the sane range SHALL be refused with the reason stated.

#### Scenario: wheel and typing

- **WHEN** the entry is open on a metric device
- **THEN** one wheel detent moves the value in kilograms
- **AND** typing a value in kilograms replaces it

#### Scenario: refused input

- **WHEN** the user types `-5` or a value outside the range
- **THEN** the value is not accepted
- **AND** the refusal says why: a sign is refused as negative, an impossible value names the range

### Requirement: Saving a weigh-in replaces today and leaves the diary alone

Saving SHALL write one row in the weight log for today, replacing any earlier value for that day. It SHALL
NOT create a diary entry, change the day's calories or change the day's macros.

#### Scenario: saving

- **WHEN** the user saves 284.0 lb today
- **THEN** the weight log holds one today row of 128.8 kg
- **AND** no diary entry is created
- **AND** the day's calorie and macro totals are unchanged

#### Scenario: correction

- **WHEN** the user saves a different weight later the same day
- **THEN** the weight log still holds one today row, with the later value

### Requirement: The weigh-in row reads back after saving

After a weigh-in is saved, quick add SHALL show today's value on the `WEIGHT` row when it is shown again,
in the unit system in force. Home and settings SHALL read the new body weight on their next load; leaving
the entry SHALL NOT relayout home.

#### Scenario: after saving

- **WHEN** the weight entry closes after a save
- **THEN** the `WEIGHT` row reads `284.0 LB` (or the metric equivalent)
- **AND** home is not redrawn until it is next shown
