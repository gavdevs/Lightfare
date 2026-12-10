# water-scale specification (delta)

## ADDED Requirements

### Requirement: Container size follows the unit system

The default container SHALL be 250 mL in metric and 8 fl oz (236.6 mL) in imperial. The section SHALL
render each system's own round vessel: a metric container is shown as `250 ML`, an imperial container
as `8 FL OZ`. A metric container SHALL NOT be presented as a ragged imperial figure such as `8.5 fl oz`.

#### Scenario: metric

- **WHEN** the unit system is metric and the container is not custom
- **THEN** the container reads `250 ML`
- **AND** the goal is stated in litres or millilitres

#### Scenario: imperial

- **WHEN** the unit system is imperial and the container is not custom
- **THEN** the container reads `8 FL OZ`
- **AND** the goal is stated in fluid ounces

#### Scenario: switching systems

- **WHEN** the user switches the unit system and the container is a preset
- **THEN** the container is re-derived from the new system's preset
- **WHEN** the user had set a custom container
- **THEN** the custom millilitre value is kept and shown in the unit system in force

### Requirement: Tapping a vessel logs it

Tapping vessel N SHALL write the day's water total to N containers and persist it immediately. No
gesture other than a tap SHALL be required to log water.

#### Scenario: logging

- **WHEN** the user taps the fourth vessel
- **THEN** the day's total is saved as four containers
- **AND** the total and remaining figures update on the same screen

### Requirement: Custom amount is always visible

The water section SHALL carry a visible custom-amount entry. It SHALL NOT be reachable only by a hold
gesture or a hidden wheel.

#### Scenario: exact entry

- **WHEN** the user wants a value that is not a whole number of containers
- **THEN** a custom-amount control is on the section, visible without any gesture
- **AND** it accepts a value in the unit system in force
