# navigation specification (delta, ui-round-4)

## ADDED Requirements

### Requirement: The settings glyph matches the icon family's size

The gear in a panel's top bar SHALL be drawn in the same glyph box as the footer's controls. It SHALL NOT
be larger than them, and it SHALL sit inside the bar's insets rather than against the frame.

#### Scenario: home top bar

- **WHEN** the home panel draws its top bar
- **THEN** the gear's box equals the footer glyph box
- **AND** the gear does not touch the screen edge
- **AND** the title and the gear share one baseline

### Requirement: The footer's left slot opens the fasting page at root

At the root panel the footer's left slot SHALL show the alarm glyph and SHALL open the fasting page. On
any panel above root the slot SHALL show the back control and pop one level. The slot SHALL never be
empty at root.

#### Scenario: root

- **WHEN** the home panel is showing
- **THEN** the left slot is the alarm glyph, described as the fasting page
- **AND** pressing it opens the fasting page

#### Scenario: sub-panel

- **WHEN** any panel above home is showing
- **THEN** the left slot is the back control
- **AND** pressing it pops one level

### Requirement: The footer's slots follow the panel

The footer SHALL carry the controls the current panel needs, and SHALL NOT duplicate a control that the
panel already draws. On the home panel the slots are the fasting page, quick add and the diary. On the food
detail panel the slots are **delete** and **save**, and the panel SHALL NOT draw its own delete/save row.

#### Scenario: food detail

- **WHEN** a logged food's detail panel is open
- **THEN** the footer's left slot is delete and the right slot is save
- **AND** no separate delete/save row is drawn inside the panel
- **AND** the same actions keep their confirm and validation behaviour

#### Scenario: home

- **WHEN** the home panel is open
- **THEN** the footer carries the fasting page, quick add and diary controls
- **AND** no delete or save control is present

#### Scenario: diary

- **WHEN** the diary panel is open
- **THEN** the right slot is the fasting page, not the diary
- **AND** the directory control is not repeated on the panel it already shows
- **AND** the left slot is the back control and the centre slot is quick add

### Requirement: The fasting window is a full-width row

The fasting page's window control SHALL be a full-width row at least two grid units tall, tappable across
its whole width, with the current window and its end time as the row's value. It SHALL NOT be a small
inline chip, and the tap target SHALL NOT depend on the text's own bounds.

#### Scenario: changing the window

- **WHEN** the fasting page is open
- **THEN** the window row spans the content width and is at least two grid units tall
- **AND** tapping anywhere on the row opens the window editor
- **AND** the row shows the window (`18:6`) and the eating time it implies

### Requirement: The diary's day bar is the first row

The diary SHALL draw the day bar — previous day, the day, next day — as its first row. No title band, no
reserved top-bar height and no empty strip SHALL sit above it.

#### Scenario: opening the diary

- **WHEN** the diary panel opens
- **THEN** the day bar is the topmost element under the top inset
- **AND** the gap between it and the first meal row is one section gap

### Requirement: The fasting graph is visible without clipping

The seven-day fast chart SHALL be drawn where it can be read: fully above the footer when the page opens,
or reachable by scrolling with its full height preserved. A chart cut by the fold or the footer is a
defect.

#### Scenario: opening the fasting page

- **WHEN** the fasting page opens with recorded fasts
- **THEN** the chart's tallest bar and its target hairline are both fully on screen
- **AND** no part of the chart sits under the footer
