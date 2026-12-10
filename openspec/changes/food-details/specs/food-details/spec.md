## ADDED Requirements

### Requirement: An entry opens a food detail

Selecting any entry in the diary or a meal MUST open a detail screen for that entry showing its name, meal, date, amount, the entry's calories and macros, the full nutrient table for the food, its serving equivalents and its source. The detail MUST be reachable for every date the diary can display, not only today.

#### Scenario: Opening an entry

- **WHEN** the user selects Natural Creamy Peanut Butter in snacks
- **THEN** a detail screen shows its name, that it is in snacks on that date, its amount and its calories
- **AND** the screen lists the full nutrient table for the food

#### Scenario: Yesterday is editable

- **WHEN** the user opens an entry from a previous day
- **THEN** the detail screen opens exactly as it does for today

### Requirement: The nutrient table is complete and honest

The detail MUST list every tracked nutrient with its value, unit and percent of daily value where one exists, ordered macros first then micronutrients, and MUST show `unknown` for a nutrient the food does not report. A nutrient without a value MUST NOT be rendered as zero.

#### Scenario: Unknown stays unknown

- **WHEN** a food reports no vitamin D
- **THEN** the vitamin D row reads unknown and carries no percentage

#### Scenario: Percent daily value

- **WHEN** a nutrient has a defined daily value and a known amount
- **THEN** its percentage is shown next to the amount

### Requirement: The amount can be changed with a live preview

The detail MUST let the user change the entry's amount by stepping it with plus and minus in the current unit, and by selecting the unit from a dropdown listing grams, ounces and servings. Tapping the amount MUST open numeric entry, with invalid values clamped or rejected. Displayed calories and macros MUST recalculate from the pending amount before saving, and saving MUST persist the new amount and refreshed totals.

#### Scenario: Stepping the amount

- **WHEN** the user increases 16 g to 32 g
- **THEN** the displayed calories and macros double before the user saves
- **AND** saving stores 32 g with the doubled totals

#### Scenario: Unit chosen from a dropdown

- **WHEN** the user opens the unit control
- **THEN** a list offers grams, ounces and servings
- **AND** choosing one re-expresses the same quantity in that unit
- **AND** there are no cycle arrows for the unit

#### Scenario: Typing the amount

- **WHEN** the user taps the amount and enters 47
- **THEN** the field holds 47 in the selected unit and the preview recalculates
- **AND** an out-of-range or non-numeric entry is clamped or rejected, never silently dropped

#### Scenario: Discarding a change

- **WHEN** the user changes the amount and leaves without saving
- **THEN** the stored entry is unchanged

### Requirement: The unit list includes the food's portions

The unit dropdown MUST offer, in addition to grams, ounces and servings, the food's own portions — the USDA household measures such as `1 pork chop` or `1 cup, sliced` with their gram weights — when the bundled data carries them. The seed MUST retain every portion with a positive gram weight, not only the first. Selecting a portion MUST set the amount to that portion's gram weight multiplied by the chosen count, and the stored value MUST remain grams.

#### Scenario: A food with portions

- **WHEN** the user opens the unit list for a pork chop that carries a `1 pork chop · 85 g` portion
- **THEN** that portion appears in the list beside grams and ounces
- **AND** choosing it with a count of 1 previews 85 g and its calories

#### Scenario: A food without portions

- **WHEN** the food carries no household portions
- **THEN** the list offers grams, ounces and servings only

### Requirement: The detail names the source of its numbers

The detail MUST state where the food's values came from: the bundled catalogue, a custom food, or a captured label.

#### Scenario: Bundled food

- **WHEN** the food came from the bundled catalogue
- **THEN** the detail credits the bundled data source

### Requirement: An entry can be deleted from its detail

The detail MUST offer deletion behind a confirmation, and deletion MUST remove the entry from that meal and update day totals.

#### Scenario: Delete with confirmation

- **WHEN** the user requests deletion and confirms
- **THEN** the entry is gone and the day's totals decrease by its amounts
