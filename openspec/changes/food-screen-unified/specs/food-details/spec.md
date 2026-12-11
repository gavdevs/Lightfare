# food-details specification (delta, food-screen-unified)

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
