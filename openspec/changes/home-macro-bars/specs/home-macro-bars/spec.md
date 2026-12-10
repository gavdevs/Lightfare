## ADDED Requirements

### Requirement: The calorie rail reads as a measurement

The remaining-calorie rail MUST be visually distinct from a section divider: a full-width track at least one grid unit tall, inset from the panel's text edges, with the consumed portion filled and a tick marking the goal, and at least two grid units of empty space above and below it. It MUST NOT share the height or weight of the hairline rules between sections.

#### Scenario: Rail versus divider

- **WHEN** the home panel is rendered
- **THEN** the calorie rail is taller than the section rules and separated from them by at least two grid units

#### Scenario: Rail reflects the numbers

- **WHEN** the day has 1,995 kcal consumed against a 2,387 kcal goal
- **THEN** the filled portion of the rail is the consumed fraction and the tick sits at the goal

### Requirement: Each macro segment is identified

Every macro row MUST carry a leading marker whose shade matches that macro's segment in the proportional bar, and each segment MUST show its percentage of the day's macro energy. The bar MUST be understandable without any caption.

#### Scenario: Matching the bar to the rows

- **WHEN** the user looks from PROTEIN's marker to the bar
- **THEN** the segment with that shade is protein's share
- **AND** the share is also stated as a percentage

#### Scenario: No energy yet

- **WHEN** the day has no macros logged
- **THEN** no segment is drawn and no percentage is shown

### Requirement: The macro bar is separated from the net-carb line

At least two grid units of vertical space MUST separate the macro bar from the net-carb line so the two are not read as one block.

#### Scenario: Spacing

- **WHEN** the home panel is measured
- **THEN** the gap between the macro bar and the net-carb line is at least two grid units

### Requirement: Net carbs have their own gauge

When a net-carb ceiling exists, the app MUST show a gauge of net carbs against that ceiling, with the ceiling marked and the over/under state stated. With no ceiling, the gauge MUST NOT be drawn.

#### Scenario: Keto ceiling

- **WHEN** the day has 33 g net carbs against a 30 g ceiling
- **THEN** the gauge is full and reads as over
- **AND** the ceiling position is visible

#### Scenario: No ceiling

- **WHEN** no net-carb ceiling is configured
- **THEN** no net-carb gauge is drawn
