# navigation specification (delta)

## ADDED Requirements

### Requirement: Top bar carries air on all sides

Every panel that draws a top bar SHALL inset its contents from the frame on all four sides and SHALL
leave a gap between the bar and the content beneath it. The bar's glyph and title SHALL NOT touch the
screen edge.

#### Scenario: gear and title on the home panel

- **WHEN** the home panel draws its top bar
- **THEN** the title and the gear have visible space above, below and to each side
- **AND** the first section beneath the bar does not butt against it

#### Scenario: settings panel

- **WHEN** the settings panel draws its top bar
- **THEN** it uses the same insets and the same gap as home

### Requirement: No empty top bar

A panel that has no title and no top-bar action SHALL NOT reserve the bar's height. Content SHALL
start at the top inset.

#### Scenario: diary

- **WHEN** the diary panel opens
- **THEN** the day bar is the first row on the screen
- **AND** no empty band is drawn above it

### Requirement: Footer left slot is the fasting page at root

At the root panel the footer's left slot SHALL show the alarm glyph and SHALL open the fasting page. On
any panel above root the slot SHALL remain the back control and SHALL pop panel history. The glyph
SHALL come from `LightIcons`.

#### Scenario: root

- **WHEN** the home panel is showing
- **THEN** the left slot is the alarm glyph, described as the fasting page
- **AND** pressing it opens the fasting page

#### Scenario: sub-panel

- **WHEN** any panel above home is showing
- **THEN** the left slot is `LightIcons.BACK`
- **AND** pressing it pops one level

### Requirement: One spacing rhythm across the tool

Row and section spacing SHALL come from the same two constants everywhere: one grid unit between rows
inside a group, two grid units around a section boundary. The diary SHALL NOT carry its own looser
values; meal rows and their expanded entries use the same rhythm as every other panel.

#### Scenario: diary meal rows

- **WHEN** the diary draws four collapsed meals
- **THEN** the gap between meal rows equals the gap between rows on any other panel
- **AND** the boundary above and below the meal group carries two units, as a section boundary does

#### Scenario: expanded meal

- **WHEN** a meal expands to its entries
- **THEN** the entry rows use the same one-unit gap
- **AND** the meal's own row is not padded differently from a collapsed one

