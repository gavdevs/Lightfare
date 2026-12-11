# sync specification (delta, sync-history)

## ADDED Requirements

### Requirement: An explicit sync asks for the contract's whole window

A sync started from `SYNC NOW` SHALL read `device.days` for the open day and the thirty preceding
days. The automatic attempt on screen-open SHALL keep its seven-day window and SHALL NOT widen.

#### Scenario: pressing SYNC NOW after a month away

- **WHEN** the owner presses `SYNC NOW` with no local rows for the last three weeks
- **THEN** the phone reads 31 days in one request
- **AND** every day the server reports is reconciled by the same five rules

#### Scenario: opening the app

- **WHEN** the screen opens and an automatic attempt runs
- **THEN** it reads at most seven days
- **AND** no second request is made in that open

### Requirement: A day can be pulled on its own

The diary SHALL offer one selectable control on the day bar, `SYNC DAY`, while sync is on and the
open day holds no local entries. Selecting it SHALL read `device.days` for that single date, record
what arrives, and read `SYNCING` until the request finishes.

#### Scenario: an empty day that the server has

- **WHEN** the owner selects `SYNC DAY` on a day with no local entries
- **THEN** the server's rows for that date appear under their meals
- **AND** the control is gone once the day holds entries

#### Scenario: a day with local entries

- **WHEN** the day already holds entries
- **THEN** no `SYNC DAY` control is drawn
- **AND** the day's rows are unchanged

#### Scenario: the server cannot be reached

- **WHEN** `SYNC DAY` fails
- **THEN** the day still renders its local rows
- **AND** one line on the sync row names the failure, with no dialog

### Requirement: An adopted row is editable on the phone

A row adopted from the server SHALL carry enough to be re-portioned: its totals and its grams, from
which a per-100 g vector is derived once and stored with the row. Editing its grams SHALL recompute
that row's nutrients and queue it for push on the same reference.

#### Scenario: re-portioned web row

- **WHEN** the owner edits an adopted row from 30 g to 45 g
- **THEN** the row's kcal and macros scale by the same factor
- **AND** the next push sends the same reference with a newer change time
