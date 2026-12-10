# fasting specification (delta)

## ADDED Requirements

### Requirement: Fasting is its own page

Fasting SHALL be a page, not a section of the home panel. The home panel SHALL NOT draw a fasting
section, a fasting caption or an inline fasting control.

#### Scenario: home

- **WHEN** the home panel draws
- **THEN** it contains no fasting section at all

#### Scenario: opening the page

- **WHEN** the user presses the alarm glyph in the footer's left slot at root
- **THEN** the fasting page opens as a panel above home
- **AND** back returns to home

### Requirement: The fasting page carries the timer and its controls

The page SHALL show the elapsed or remaining time prominently, the window in force, a start or end
action, and the alarm control. The window SHALL be editable on the page without a trip to Settings.

#### Scenario: idle

- **WHEN** no fast is running
- **THEN** the page shows the preset window, the alarm control and a start action
- **AND** tapping the window opens the window editor in place

#### Scenario: active

- **WHEN** a fast is running
- **THEN** the page shows the remaining time and the window
- **AND** the end action and the alarm control are both visible

### Requirement: Recent fasts are drawn as a graph

The fasting page SHALL draw a small history graph of recent days: each day's fast length against the
target window. It SHALL be a visual chart, not a text table.

#### Scenario: history

- **WHEN** the page opens with recorded fasts
- **THEN** a chart shows recent days with their fast length against the target
- **AND** a day that met the target reads differently from one that fell short
- **AND** a day without a recorded fast is drawn as absent, not as zero
