# quick-add specification (delta, ui-choice-and-typing)

## ADDED Requirements

### Requirement: Quick add's rows use the panel they are given

Each quick add row SHALL be at least three grid units tall, carry a glyph of at least two grid units on
its leading edge, and a label one type size larger than today's. The panel SHALL keep exactly its four
meal rows in clock order followed by the weight row, and SHALL NOT add copy or explanation text.

#### Scenario: reading the panel

- **WHEN** quick add is opened
- **THEN** five rows are drawn, each at least three grid units tall
- **AND** each glyph measures at least two grid units
- **AND** tapping a row still opens that meal's food search, or today's weigh-in

#### Scenario: the clock keeps picking the meal

- **WHEN** the panel opens at 13:20
- **THEN** the row for the meal the clock is in is still the one preselected
