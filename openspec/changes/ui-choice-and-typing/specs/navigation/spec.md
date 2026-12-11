# navigation specification (delta, ui-choice-and-typing)

## ADDED Requirements

### Requirement: A set-valued control opens a full-page picker

Every control that chooses one value from a fixed set SHALL open a full-page picker panel, and SHALL
NOT change its value on a repeated tap of the row itself. The picker SHALL be one shared component
used by every such control, not a per-screen implementation.

#### Scenario: choosing from a set

- **WHEN** a row whose value comes from a fixed set is tapped
- **THEN** a full-page picker panel opens
- **AND** the value does not change until a row in the picker is tapped

### Requirement: The picker's shape

The picker panel SHALL carry the owning row's title in its top bar with the standard top-left back
control, then one row per option: full content width, text centred horizontally, hairlines between
rows, and the current value distinguished without a rounded or filled container. Each row SHALL be at
least two grid units tall.

Accessibility labels SHALL describe the option and its state, e.g. `Grams, selected`.

#### Scenario: picking a value

- **WHEN** an option row is tapped
- **THEN** that value is stored and the picker closes
- **AND** the row behind it shows the new value without a restart

#### Scenario: backing out

- **WHEN** the back control is pressed in the picker
- **THEN** the value is unchanged
- **AND** the previous panel is shown

### Requirement: The diary row's chevron and its plus are separate targets

In a meal row on the diary, the disclosure chevron SHALL sit at the leading edge, before the meal's
name, and the plus SHALL sit at the trailing edge. The two targets SHALL be separated by at least one
grid unit, and neither SHALL be reachable by a tap aimed at the other.

#### Scenario: expanding a meal

- **WHEN** the chevron at the leading edge of a meal row is tapped
- **THEN** that meal expands or collapses
- **AND** no add flow opens

#### Scenario: aimed at the plus

- **WHEN** the plus at the trailing edge of a meal row is tapped
- **THEN** the add screen opens for that meal
- **AND** the accordion does not change

### Requirement: The plus opens food search directly

A meal row's plus SHALL open the add screen for that meal in one step. No intermediate chooser panel
SHALL be drawn: the `ADD FOOD` / `COPY FROM YESTERDAY` pair is removed from the diary, and copying
lives on the add screen.

#### Scenario: adding a food

- **WHEN** a meal row's plus is tapped
- **THEN** the add screen opens with the search field ready, targeted at that meal
- **AND** no chooser appears first

### Requirement: The footer spreads four slots evenly when fasting is off

With fasting disabled, the footer SHALL draw the four remaining slots — home, diary, quick add,
settings — spread evenly across the full bar width, at their existing glyph size and bar height. With
fasting enabled it SHALL draw all five as today.

#### Scenario: fasting off

- **WHEN** fasting is turned off in settings
- **THEN** four slots are drawn, evenly spaced, centred in the bar
- **AND** no fasting glyph, route or panel exists
- **AND** the bar keeps its height and the glyphs keep their size

## ADDED Requirements

### Requirement: Quick add's rows fill the panel

Quick add's rows SHALL use the panel: each row at least three grid units tall, its glyph at least two
grid units, and its label at the next size up from today's. The panel SHALL keep its four meal rows in
clock order followed by the weight row, and SHALL NOT gain a row.

#### Scenario: opening quick add

- **WHEN** the quick add panel is opened
- **THEN** each row is at least three grid units tall with a two-grid-unit glyph
- **AND** the four meals and the weight row are present in their existing order
