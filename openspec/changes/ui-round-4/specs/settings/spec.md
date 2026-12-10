# settings specification (delta, ui-round-4)

## ADDED Requirements

### Requirement: Settings section titles are white and separated

Each settings group title (`UNITS`, `BODY`, `GOAL`, `WATER & FASTING`, `DATA`) SHALL be drawn in the
content colour — white — not the lightened grey used for row labels. Groups SHALL be separated by two grid
units above the title and one grid unit between the title and its first row, so a new group reads as a new
block rather than another row.

#### Scenario: scrolling settings

- **WHEN** the settings panel draws
- **THEN** every group title is white
- **AND** each title has two grid units of space above it
- **AND** the rows inside a group stay at the normal row pitch

#### Scenario: group boundary

- **WHEN** the last row of one group is followed by the next group's title
- **THEN** the boundary carries the section gap, not a bare hairline and not the row gap
