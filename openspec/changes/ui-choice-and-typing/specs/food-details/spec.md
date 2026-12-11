# food-details specification (delta, ui-choice-and-typing)

## ADDED Requirements

### Requirement: The logged item's amount is typed as well as stepped

In the logged-item view the amount SHALL be editable by tapping the number, opening text entry
prefilled with the current amount and `SET` to commit, with the same validation and notices as the add
flow. `−` and `+` SHALL keep their behaviour but gain a hit area of at least two grid units per side
and a larger glyph, and SHALL move by the unit's step (5 g, 0.5 oz, 0.5 serving, 1 portion).

#### Scenario: correcting an amount

- **WHEN** the amount of a logged entry is tapped and `120` submitted
- **THEN** the entry's amount becomes 120 in its current unit
- **AND** the displayed energy and macros follow it before saving

#### Scenario: a step keeps grams canonical

- **WHEN** the unit is ounces and `+` is pressed
- **THEN** the count moves 0.5 oz
- **AND** the stored value remains grams

### Requirement: The unit list is a picker over every portion

The logged-item view's unit control SHALL open the shared full-page picker rather than expanding a
list inside the panel, and SHALL offer grams, ounces, serving and every household portion stored for
that food, each by label and gram weight. The current unit SHALL be marked; choosing one SHALL close
the picker and re-express the amount.

#### Scenario: switching to a portion

- **WHEN** a portion row is chosen from the picker
- **THEN** the amount reads one of that portion
- **AND** its gram weight is what the entry holds when saved
