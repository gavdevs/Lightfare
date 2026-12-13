# sync specification (delta, log-any-day)

## ADDED Requirements

### Requirement: Every weigh-in is queued for the server

A weigh-in written on the phone SHALL store one `weights` row for its date and SHALL queue that row
for the server on the reference `weight:<date>`, whatever surface wrote it. A second weigh-in for the
same date SHALL keep one row and SHALL queue it again.

#### Scenario: saving a weigh-in

- **WHEN** a weigh-in is saved from the weigh-in screen
- **THEN** `weight:<date>` is queued with the save's change time
- **AND** the next attempt sends it in `device.push` as `{ date, kg, clientUpdatedAt }`

#### Scenario: correcting the same day

- **WHEN** the same date is saved again with a different value
- **THEN** one `weights` row holds the later value
- **AND** the reference is queued again with the later change time

### Requirement: A weigh-in stored before sync was on is pushed

A stored weigh-in with no mark SHALL be pushed on the next attempt once sync is on, bounded by the
same batch limit as the rest of the queue. Its reference SHALL be derived from the date, never from a
fresh identifier, so repeated attempts cannot duplicate the day.

#### Scenario: enabling sync on a phone with weigh-ins already logged

- **WHEN** sync is enabled on a phone whose `weights` table holds rows from before it existed
- **AND** an attempt runs
- **THEN** those dates are pushed on `weight:<date>`
- **AND** the server's `weight_entries` holds one row per date

#### Scenario: the batch limit

- **WHEN** more weigh-ins are unmarked than fit in one attempt
- **THEN** the excess stays queued and is sent by a later attempt
- **AND** no date is skipped permanently

### Requirement: The sync status counts weigh-ins

The one-line sync status SHALL count pending weigh-ins and pending day totals in the same number it
reports for pending entries, and SHALL NOT word that number as entries only.

#### Scenario: one weigh-in waiting

- **WHEN** a weigh-in is queued and the server is unreachable
- **THEN** the status line reports one item pending
- **AND** it does not say entries while a weigh-in is what is waiting
