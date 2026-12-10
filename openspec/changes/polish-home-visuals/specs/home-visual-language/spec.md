## ADDED Requirements

### Requirement: Scrollable panels draw no scroll bar

The home, diary, meal and add panels MUST scroll without drawing a scroll thumb or reserving a right-hand gutter. `LightScrollBarPosition` in the in-tree SDK MUST gain a `None` member whose gutter is zero and which draws nothing. Panels that scroll MUST use `None`. Wheel and key scrolling MUST continue to work.

#### Scenario: Overflowing home draws no bar

- **WHEN** the home content is taller than the viewport and the user scrolls to the end
- **THEN** no thumb, track or gutter is drawn at any point
- **AND** the final section is fully reachable

#### Scenario: Scroll state still moves

- **WHEN** the user turns the wheel while the home panel is scrollable
- **THEN** the scroll offset changes and the content follows

### Requirement: Panels use symmetric full-width gutters

Every main panel MUST apply the same left and right inset from a single constant of one grid unit (15 dp) and MUST fill the panel's width. No panel may reserve a wider right gutter than its left.

#### Scenario: Both insets measure equal

- **WHEN** the rendered home panel is measured
- **THEN** the left and right content insets are equal within one pixel

### Requirement: Home section order

The home panel MUST present sections in this order: remaining calories, macros, water, fasting, micronutrients, last seven days. No other content may appear above the remaining-calories section.

#### Scenario: Section sequence

- **WHEN** the home panel is read top to bottom
- **THEN** the order is remaining, macros, water, fasting, micronutrients, week
- **AND** micronutrients appear below both water and fasting

### Requirement: Micronutrients are named in full

The micronutrient section label MUST read `MICRONUTRIENTS` together with the tracked count. The word `MICROS` MUST NOT appear anywhere in the app's user-facing strings.

#### Scenario: Label text

- **WHEN** the home panel renders the micronutrient section
- **THEN** its header reads `MICRONUTRIENTS · n OF 12 TRACKED`
- **AND** a string search for `MICROS` as a standalone word finds nothing

### Requirement: One icon family

Every icon MUST come from `LightIcons`. The tool MUST NOT draw its own icon glyphs, with one
exception: the disclosure chevron, which the SDK set does not carry. Emoji and image assets MUST NOT
be used as icons.

#### Scenario: No mixed stroke weights

- **WHEN** any screen renders an icon
- **THEN** it is an SDK icon, and no locally drawn glyph appears on the same screen beside it

### Requirement: Section headers are text anchors

A section header MUST be a caps label with no icon. An SDK icon MAY appear on a control where it
carries meaning the label cannot, such as the alarm a fast ends with.

#### Scenario: The root footer offers no home control

- **WHEN** the footer is drawn at the root, where no panel stands behind it
- **THEN** the left slot is empty, and every icon in the bar is an SDK icon

### Requirement: Quantitative visuals driven by real totals

The panel MUST render, from the same day totals the text uses: a remaining-calorie bar against the goal, a proportional three-segment macro bar, eight discrete water blocks for the water goal, a fasting elapsed-versus-target indicator with the eat-window clock, and a seven-day calorie sparkline. A nutrient with no value MUST render as unknown and MUST NOT be drawn as zero in any bar, block or sparkline point.

#### Scenario: Macro bar proportions

- **WHEN** a day has 142 g protein, 68 g carbohydrate and 134 g fat
- **THEN** the three segments are sized by energy share (protein×4, carbs×4, fat×9) and sum to the full bar width

#### Scenario: Unknown nutrient stays unknown

- **WHEN** a day reports no vitamin D
- **THEN** the vitamin D row reads unknown
- **AND** no bar or block implies a zero value

#### Scenario: Empty day is a gap

- **WHEN** a day in the last seven has no entries
- **THEN** its sparkline point is absent rather than drawn at zero

### Requirement: Numbers lead, words follow

Every primary value on the home panel MUST be at least 24 dp and visually dominant over its label. Labels MUST be caps in the secondary content colour at 10–11 dp. No section may contain more than one line of prose.

#### Scenario: Visual hierarchy

- **WHEN** a section is rendered
- **THEN** its numeric value is larger than its label and its unit is smaller than its value
