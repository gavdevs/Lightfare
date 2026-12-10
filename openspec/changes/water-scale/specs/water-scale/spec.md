## ADDED Requirements

### Requirement: Water is set by a scale, not repeated adds

The home panel MUST render the day's water as a row of container glyphs with the total above them. Turning the wheel over the section MUST change the total by one container per step, updating the glyphs and the number together. There MUST NOT be an add button that only ever increases the total.

#### Scenario: Turning the wheel

- **WHEN** the user turns the wheel one step with the water section focused
- **THEN** the total increases by one container volume
- **AND** one more glyph fills

#### Scenario: Turning back

- **WHEN** the user turns the wheel the other way
- **THEN** the total decreases by one container
- **AND** the glyph fills revert

### Requirement: A specific glass can be selected

Selecting a glyph MUST set the day's total to that glyph's position in one action, so an over-count is corrected without stepping backwards repeatedly.

#### Scenario: Jumping to five glasses

- **WHEN** the total is seven glasses and the user selects the fifth glyph
- **THEN** the total becomes five glasses

### Requirement: Partial and excess amounts are represented

A total that is not a whole number of containers MUST render a partially filled glyph rather than rounding to full or empty. A total beyond the glyph row MUST show the excess count alongside the row.

#### Scenario: Half a glass

- **WHEN** the total is 125 ml with a 250 ml container
- **THEN** one glyph is drawn partially filled
- **AND** the total reads 4.2 fl oz

#### Scenario: Beyond the row

- **WHEN** the total exceeds the glyph capacity of the row
- **THEN** the row shows the overflow as a count and the total stays correct

### Requirement: A custom amount can be entered

The section MUST offer a custom amount entry for bottles and partial glasses, with the container size selectable in settings (8 fl oz, 16 fl oz, custom). Changing the container MUST NOT change the stored total.

#### Scenario: Bottle

- **WHEN** the user logs a 16 fl oz bottle with the container set to bottle
- **THEN** the total increases by 16 fl oz in one step

### Requirement: Water is stored as one total per day

The day's water MUST be stored as a single total rather than an append-only list, so repeated adjustments cannot be double-counted. Existing per-press rows MUST be summed into daily totals when upgrading.

#### Scenario: No double count

- **WHEN** the user adjusts the total up and back down and the app is restarted
- **THEN** the stored total equals the last value shown

#### Scenario: Upgrade preserves history

- **WHEN** an install with three 250 ml rows on one day upgrades
- **THEN** that day holds a single 750 ml total
