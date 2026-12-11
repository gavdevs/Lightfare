# add-food specification (delta, ui-choice-and-typing)

## ADDED Requirements

### Requirement: The amount is typed, not counted

The add flow's amount SHALL be editable by tapping the number itself, which SHALL open text entry
prefilled with the current amount and a `SET` submit. A submitted number SHALL replace the amount; a
submission that is not a positive number SHALL leave the amount unchanged and show a specific notice.

`−` and `+` SHALL remain beside the number, each with a hit area of at least two grid units per side
and a glyph larger than today's, and SHALL move the amount by the unit's step.

#### Scenario: typing an amount

- **WHEN** the amount is tapped
- **THEN** text entry opens with the current amount filled in
- **AND** submitting `50` sets the amount to 50 in the current unit

#### Scenario: a bad amount

- **WHEN** `0`, `-5` or text is submitted as the amount
- **THEN** the amount is unchanged
- **AND** a notice says what was refused

#### Scenario: stepping instead

- **WHEN** `+` is pressed in grams
- **THEN** the amount moves 5 g
- **AND** the target is at least two grid units per side

### Requirement: The step sizes match how the numbers are used

One step SHALL be 5 for grams, 0.5 for ounces, 0.5 for servings and 1 for a USDA portion. Steps SHALL
belong to the unit, live in `domain/`, and be covered by JVM tests.

#### Scenario: going from 100 g to 50 g

- **WHEN** the unit is grams and the amount is 100
- **THEN** ten `−` presses reach 50
- **AND** an empty amount is never produced

### Requirement: Every serving the food has is offered

The add flow's unit control SHALL open the full-page picker and SHALL list, in order: grams, ounces,
the food's serving, then every household portion the catalogue stores for that food.

#### Scenario: a food with several portions

- **WHEN** the unit control of a food with three USDA portions is tapped
- **THEN** the picker lists grams, ounces, serving and all three portions
- **AND** each portion row reads its own label and gram weight, e.g. `1 PORK CHOP - 85 G`

### Requirement: A portion is chosen and weighted on its own terms

Choosing a portion SHALL start at one measure of it and its own gram weight. Choosing grams, ounces or
serving SHALL keep the canonical grams and re-express the count.

#### Scenario: choosing a portion

- **WHEN** the second portion in the list is chosen
- **THEN** the amount reads one of it and its gram weight is what is stored on save

#### Scenario: a food with none

- **WHEN** a food without portions opens the unit picker
- **THEN** exactly grams, ounces and serving are listed

### Requirement: Copying yesterday is a row on the add screen

`COPY FROM YESTERDAY` SHALL be a row on the add screen, not a step before it. It SHALL appear only
when the same meal on the previous day has at least one entry, and tapping it SHALL open the existing
copy panel for that meal and day.

#### Scenario: yesterday had a lunch

- **WHEN** the add screen opens for lunch and yesterday's lunch has entries
- **THEN** a `COPY FROM YESTERDAY` row is present
- **AND** tapping it opens the copy panel for yesterday's lunch

#### Scenario: yesterday was empty

- **WHEN** yesterday's same meal has no entries
- **THEN** no copy row is drawn
