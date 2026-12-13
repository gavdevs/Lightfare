# navigation specification (delta, log-any-day)

## ADDED Requirements

### Requirement: The logging destination is labelled LOG

The menu row that opens the add flow SHALL read `LOG`. Its position, glyph, type role and destination
SHALL be unchanged, and the label SHALL stay on one line.

#### Scenario: opening the menu

- **WHEN** the owner opens the menu
- **THEN** the third row reads `LOG`
- **AND** selecting it opens the add flow as `LOG FOOD` did

#### Scenario: nothing else renames

- **WHEN** the menu is compared with the previous build
- **THEN** only that one label differs
