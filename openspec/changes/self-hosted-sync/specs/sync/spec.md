# sync specification (delta, self-hosted-sync)

## ADDED Requirements

### Requirement: Sync is off until the owner names a server

The app SHALL hold a stored server origin and a stored sync setting, both empty/false on a fresh
install and after a data wipe. While either is unset the app SHALL issue no sync request of any
kind, and every screen SHALL behave exactly as it does today.

#### Scenario: fresh install

- **WHEN** the app is first opened after install
- **THEN** Settings shows the sync section as `OFF`
- **AND** no request is made to any host other than Fat Secret, and only if that is turned on

#### Scenario: a configured server with sync turned off

- **WHEN** an origin is stored and the owner turns sync off
- **THEN** no push and no state read is issued
- **AND** the stored origin is kept so turning it back on needs no retyping

### Requirement: Logging never waits for the server

Every write path SHALL commit to the local database first and return, whether the server is
reachable, slow, refusing or absent. A change SHALL leave a `queued` mark in the same transaction, so
a batch can be rebuilt after a crash, a forced stop or an arbitrarily long time offline.

#### Scenario: logging with no network

- **WHEN** the owner logs a food with the server unreachable or with no radio at all
- **THEN** the entry appears in the diary immediately
- **AND** the sync row shows it as pending
- **AND** no error is shown and nothing is rolled back

#### Scenario: a crash with pending changes

- **WHEN** the app is force-stopped with three queued entries and reopened the next day
- **THEN** all three are still queued
- **AND** the next sync sends them without the owner re-entering anything

### Requirement: A reconnect is observed at the next foreground

Because the SDK forbids service lookup and receiver registration, the app SHALL NOT listen for
connectivity events. It SHALL instead attempt one sync when the screen opens while sync is on and
either something is queued or more than an hour has passed since the last attempt, and SHALL stop
after that one attempt.

#### Scenario: back in signal after a day offline

- **WHEN** the phone regains a connection and the owner opens the app
- **THEN** one sync is attempted without the owner pressing anything
- **AND** the queued entries are pushed
- **AND** a failure to reach the server ends the attempt with no retry until the next open

#### Scenario: opening the app repeatedly

- **WHEN** the owner opens the app four times in ten minutes with nothing queued
- **THEN** at most one pull is issued in that window

### Requirement: Connecting is a disclosure, not a toggle

The sync row SHALL open a disclosure panel while sync is off, and only that panel's confirming
control SHALL enable it. The panel SHALL name what leaves the phone — food entries with their grams
and nutrients, water totals, weigh-ins — and SHALL state what never leaves: the food catalogue, Fat
Secret cache rows, fasts, meal skips and custom foods.

#### Scenario: pressing the row while off

- **WHEN** the owner presses `SELF-HOSTED SYNC` while it is off and no origin is stored
- **THEN** the origin entry opens first and nothing is stored by opening it
- **AND** when an origin is saved the disclosure panel opens in its place

#### Scenario: confirming

- **WHEN** the disclosure's confirming control is pressed
- **THEN** sync is enabled and the row reads `ON`
- **AND** back leaves it off, with the origin still stored

### Requirement: The server origin is validated before it is stored

The app SHALL accept only an `http` or `https` origin with a host, and SHALL refuse a URL carrying
credentials, a path, a query or a fragment, saying so on the entry screen instead of storing it.

#### Scenario: a URL with a path

- **WHEN** the owner types `https://example.dev/trpc`
- **THEN** nothing is stored and one line says to enter the server origin without a path

#### Scenario: a bare host

- **WHEN** the owner types `192.168.1.20:8091`
- **THEN** nothing is stored and one line says to start with `http://`

### Requirement: Every pushed row carries a reference and a change time

Each entry, water total and weigh-in SHALL carry a reference that is assigned locally and never
changes, and a change time that is bumped on every local edit to that row. Entries created before
this change SHALL derive their reference from the row's identity deterministically, not from a fresh
identifier.

#### Scenario: pushing the same batch twice

- **WHEN** a batch is pushed, its response is lost, and the identical batch is pushed again
- **THEN** the server's day holds one row per entry, not two
- **AND** both pushes are answered as accepted, with no user-visible message

#### Scenario: editing a synced entry

- **WHEN** the owner changes a pushed entry's grams and syncs
- **THEN** the server's copy carries the new grams
- **AND** the row is not duplicated

### Requirement: A stale push never overwrites a newer write

When the server reports an item as stale, the app SHALL mark it pushed and adopt the server's copy on
the next pull, rather than retrying the same value or deleting the local row.

#### Scenario: server holds a newer edit

- **WHEN** the push of a row is answered as stale
- **THEN** the app stops retrying that row
- **AND** the next pull replaces the local values with the server's
- **AND** the sync row reports success rather than an error

### Requirement: A local delete after a push is propagated

Deleting an entry that was already pushed SHALL leave a local tombstone, and the next push SHALL
send that reference as a delete so the server does not keep a row the phone no longer shows.

#### Scenario: deleting a synced entry

- **WHEN** the owner deletes an entry that has been pushed and syncs
- **THEN** the server no longer lists that entry
- **AND** the tombstone is dropped after the push is accepted, so later pushes do not repeat it

### Requirement: A pull reconciles a bounded window of days

After a push, and on the first attempt of a foreground, the app SHALL read the open day and the six
preceding days and merge them by reference: rows it does not hold are added, rows with a queued local
change are left alone, older local rows are replaced by newer server rows, and server deletions drop
local rows that are not queued.

#### Scenario: a food logged on the web

- **WHEN** an entry is added on the web for today and the phone syncs
- **THEN** the entry appears in the phone's diary
- **AND** its totals match the web's

#### Scenario: an entry deleted on the web

- **WHEN** an entry is deleted on the web and the phone syncs
- **THEN** the phone's diary no longer shows it

#### Scenario: a local edit and a server edit on the same row

- **WHEN** a row has a queued local change and an older server copy
- **THEN** the local change survives and is pushed
- **AND** nothing is silently discarded

### Requirement: Local-only is the resting state

Every screen SHALL read from the local database alone. A missing, slow or refusing server SHALL
produce one line on the sync row and SHALL NOT produce a dialog, an empty diary, or a blocked
screen, and the pending batch SHALL remain pending.

#### Scenario: server unreachable

- **WHEN** the origin resolves to nothing and a sync is attempted
- **THEN** the diary, water, weight and fasting screens are unchanged
- **AND** the sync row reads that the server is unreachable with the number pending

#### Scenario: refused token

- **WHEN** the server answers 401
- **THEN** the sync row says the token was refused
- **AND** nothing is marked pushed and nothing is deleted locally

#### Scenario: a different protocol

- **WHEN** the handshake answers a protocol other than 1
- **THEN** the row names the protocol the server reports
- **AND** no push is attempted

### Requirement: Server targets survive offline and are labelled

When the server's state read supplies an active plan, the app SHALL store those targets locally,
label the target row as coming from the server, and keep using the last known targets while the
server is unreachable. A local settings change to stats or preset SHALL return the app to locally
computed targets.

#### Scenario: pulling a plan

- **WHEN** the server reports an active plan with targets
- **THEN** the home target line uses those numbers
- **AND** the row says the targets come from the server

#### Scenario: offline the next morning

- **WHEN** the app opens with no network and a server plan was pulled yesterday
- **THEN** the same targets are shown, with no error

#### Scenario: the plan goes away

- **WHEN** the server reports no active plan
- **THEN** the app computes targets locally as before
- **AND** the label returns to the local one

### Requirement: Nothing syncs while the panel is dark

A sync SHALL run only from the explicit control or the single foreground attempt, in the scope that
started it, and SHALL be cancelled when the app pauses. No ticker, retry loop or background worker
SHALL issue sync requests, and a failed attempt SHALL NOT re-arm itself.

#### Scenario: pressing sync then locking the phone

- **WHEN** a sync is started and the app is paused before the response arrives
- **THEN** the request is cancelled
- **AND** nothing is partially marked pushed
