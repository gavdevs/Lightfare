## ADDED Requirements

### Requirement: The fasting page is the only fasting surface

The fasting page SHALL be reached from the footer's left slot at the root, which SHALL carry the alarm
glyph. Back SHALL return to home. Home SHALL carry no fasting section, control or word. The alarm
glyph SHALL remain the footer's left control whenever the panel is at the root.

#### Scenario: opening fasting from home

- **WHEN** the user presses the footer's alarm glyph on home
- **THEN** the fasting page opens
- **AND** the footer shows back in its left slot
- **AND** back returns to home

### Requirement: The fasting page reads at a distance

No text on the fasting page SHALL be smaller than `Detail`. The running timer SHALL be `Heading`. The
window line and the alarm row SHALL be `Detail`, lightened where they are supporting text. Rows SHALL
be separated by 0.6 grid units, a header SHALL sit 0.4 grid units above its first row, and section
boundaries SHALL carry two grid units. No element SHALL use `Superfine`, `Micro`, or `Fine`.

#### Scenario: reading the page

- **WHEN** the fasting page draws
- **THEN** every text run is at least `Detail`
- **AND** the timer is `Heading`
- **AND** the spacing follows the documented rhythm

### Requirement: Fasting controls are rows

Start and end SHALL be one full-width bordered row, not a caption. The chosen window (`18:6`) SHALL be
a tappable row that opens the window editor directly beneath it, in place, offering 12:12, 14:10, 16:8,
18:6, 20:4 and a custom 1–23 hour length. The alarm SHALL be a row with an explicit on/off state that
toggles the window alert. The start/end row, window row and alarm row SHALL all be visible without
scrolling.

#### Scenario: changing the window

- **WHEN** the user taps the window row
- **THEN** the window choices appear beneath it
- **AND** choosing one updates the window and closes the choices
- **AND** no fast is started by the change

#### Scenario: turning the alarm off

- **WHEN** the alarm row is on and the user taps it
- **THEN** the row reads `OFF`
- **AND** the pending window alert is cancelled
- **AND** any running fast keeps running

### Requirement: History numbers sit under the controls

The page SHALL show the current streak of days that met the target, the average fast length over the
last seven completed fasts, and the longest fast in that window. Each SHALL be a `Detail` label with a
`Paragraph` value. A value with nothing to measure SHALL read `UNKNOWN`; it SHALL NOT read zero.

#### Scenario: no completed fasts

- **WHEN** the fasts table holds no completed fast
- **THEN** streak, average and longest all read `UNKNOWN`

#### Scenario: seven completed fasts

- **WHEN** seven completed fasts exist
- **THEN** the average is their mean length
- **AND** the longest is the longest of the seven
- **AND** the streak counts consecutive days ending today that met the target

### Requirement: A seven-day fast chart

The page SHALL draw seven columns, one per calendar day ending today. A fast belongs to the local
day it completed, so an overnight fast fills the day its eating window opened. A day with no
recorded fast SHALL draw no bar at all: no baseline, no zero-height bar, and no fill in its column.
Corners SHALL stay square, and the only text on the chart SHALL be one day initial per column at
`Detail`, except for the empty-week line below.

#### Scenario: a week with a gap

- **WHEN** three of the last seven days hold a completed fast
- **THEN** three bars are drawn
- **AND** the other four columns are empty
- **AND** the target hairline still crosses the whole chart

### Requirement: A week without a completed fast says so

When none of the seven days holds a completed fast, the chart SHALL draw no bars and no target
hairline. It SHALL draw one lightened `Detail` line reading `NO COMPLETED FASTS YET` inside the chart
area. It SHALL NOT draw a zero bar, a zero-height bar, or a bare dashed baseline with nothing else.

#### Scenario: an empty week

- **WHEN** the last seven days hold no completed fast
- **THEN** no bar and no target hairline are drawn
- **AND** `NO COMPLETED FASTS YET` is drawn inside the chart area at `Detail`, lightened

### Requirement: The history heading is never cut by the fold

The `HISTORY` heading and the streak, average and longest rows it titles SHALL be drawn at their full
height. When the page is taller than the viewport it SHALL scroll without a visible bar, and no
heading or row SHALL be partially cut by the footer when the page opens.

#### Scenario: opening the fasting page

- **WHEN** the fasting page opens with no completed fasts
- **THEN** the `HISTORY` heading is drawn whole above the footer
- **AND** the streak, average and longest rows are reachable by scrolling at full height

### Requirement: Bars read against the window

Each known day SHALL draw one bar scaled to the target or the week's longest fast, whichever is
greater, with eight per cent headroom. Bars that met the target SHALL use the content colour; bars
that fell short SHALL use the lighter secondary ink. The target SHALL be a dashed 1 dp hairline
across the full chart.

#### Scenario: a short day

- **WHEN** a day's fast is shorter than the target
- **THEN** its bar is drawn in the lighter ink below the target line

### Requirement: The chart reads the fasts table

The history SHALL come from the existing `fasts` table through one DAO query returning the last seven
completed fasts, newest first. A pure function SHALL bucket a completed fast against the target as
met, short or absent, and SHALL be covered by a JVM unit test.

#### Scenario: bucketing

- **WHEN** a 16 hour window is applied to a completed 16 hour fast
- **THEN** the bucket is met
- **AND** a 15 hour fast is short
- **AND** a day with no fast is absent
