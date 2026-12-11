# settings specification (delta, ui-choice-and-typing)

## ADDED Requirements

### Requirement: Every set-valued settings row opens the picker

Each settings row that picks one of a fixed set SHALL open the shared full-page picker and SHALL NOT
change its value when tapped again: unit system, default serving unit, sex, activity level, diet
preset, goal rate, water container and fasting window. Numeric rows keep their text entry. The settings
panel SHALL contain no control that cycles a value on repeat taps.

#### Scenario: changing the unit system

- **WHEN** the unit-system row is tapped
- **THEN** a picker lists every unit system, the current one marked
- **AND** tapping one stores it and closes the picker

#### Scenario: no cycling left

- **WHEN** the settings surface is searched for a value-cycling control
- **THEN** none exists

### Requirement: Fasting is a feature switch above the alarm switch

Settings SHALL carry a `FASTING` row that turns the whole fasting feature on or off, and below it, only
while the feature is on, the existing `FAST ALARM` row. Turning the feature off SHALL stop scheduling
the alarm, remove the fasting slot from the footer, remove the home fasting block, and close every
route into the fasting page. Turning it back on SHALL restore all of them without a restart. Default
SHALL be on, and an install that predates the switch SHALL read as on.

#### Scenario: turning fasting off

- **WHEN** `FASTING` is turned off
- **THEN** the alarm row disappears and no alarm is scheduled
- **AND** the footer draws four slots and the home fasting block is gone
- **AND** no gesture or control reaches the fasting page

#### Scenario: turning it back on

- **WHEN** `FASTING` is turned on
- **THEN** the alarm row returns with its previous value
- **AND** the fifth footer slot and the home fasting block return
