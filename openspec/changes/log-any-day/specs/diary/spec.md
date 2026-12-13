# diary specification (delta, log-any-day)

## ADDED Requirements

### Requirement: Any day the diary can show can be logged

The diary SHALL draw a meal row's add control for every open date up to and including today, not only
today. A date later than today SHALL remain unreachable, so the control cannot appear for a day that
has not happened.

#### Scenario: adding food to a past day

- **WHEN** the diary is opened on a date before today and a meal row is expanded
- **THEN** that row draws its add control
- **AND** selecting it opens the add flow for that date

#### Scenario: today is unchanged

- **WHEN** the diary is opened on today
- **THEN** every meal row draws its add control exactly as before

### Requirement: The add flow names the day it writes

The add flow SHALL show the date it writes whenever that date is not today, in the panel's top bar
beside the meal. The floating plus on the diary SHALL open the add flow for the day on screen. Neither
control SHALL open today's flow while a past day is displayed.

#### Scenario: the plus on a past day

- **WHEN** the owner is on the diary at `FRI 11` and selects the floating plus
- **THEN** the add panel's top bar reads the meal and `FRI 11`
- **AND** the row that is saved belongs to `2026-12-11`

#### Scenario: the top bar on today

- **WHEN** the add flow is opened for today
- **THEN** the top bar reads as it does now, with no date added

### Requirement: A weigh-in belongs to the day it is logged for

The add flow's weigh-in row SHALL write the date being viewed, and the weigh-in screen SHALL show the
value already stored for that date. A weigh-in logged from a past day SHALL NOT write today's date.

#### Scenario: a weigh-in for a past day

- **WHEN** the owner opens `WEIGH IN` from Friday's add flow and saves 283 lb
- **THEN** `2026-12-11` stores 128.4 kg
- **AND** today's weigh-in is untouched
- **AND** Friday's diary day reads the new value

### Requirement: A past day's add flow opens its chooser

On a date before today, the diary's floating add control SHALL open the add flow's chooser —
`ADD TO · <day>`, the four meals and the weigh-in row — rather than opening a meal directly, so that
a weigh-in can be logged for that date. Selecting a meal from the chooser SHALL then open that meal's
search as it does today. On today the control SHALL keep opening the meal the clock is in.

#### Scenario: the plus on a past day

- **WHEN** the diary is open on `FRI 11` and the floating add control is selected
- **THEN** the add flow reads `ADD TO · FRI 11` and lists the four meals and `WEIGH IN`
- **AND** selecting `WEIGH IN` opens the weigh-in screen for `2026-12-11`
- **AND** selecting a meal opens that meal's search for `2026-12-11`

#### Scenario: today is unchanged

- **WHEN** the floating add control is selected on today
- **THEN** the add flow opens the meal the clock is in, exactly as before
