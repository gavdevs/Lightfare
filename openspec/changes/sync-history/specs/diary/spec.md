# diary specification (delta, sync-history)

## ADDED Requirements

### Requirement: The day bar carries at most one sync action

The diary's day bar SHALL draw `SYNC DAY` as a wheel-selectable action, in the same position and
type role as the existing day controls, only when sync is on and the open day has no entries. It
SHALL NOT replace, crowd or resize the day label, and it SHALL disappear rather than grey out once
the day holds rows.

#### Scenario: a day the phone knows nothing about

- **WHEN** the diary is opened on a date with no local entries and sync is on
- **THEN** the day bar carries the date and `SYNC DAY`
- **AND** the meal rows below read as empty

#### Scenario: sync is off

- **WHEN** sync is off
- **THEN** no `SYNC DAY` action is drawn on any day
