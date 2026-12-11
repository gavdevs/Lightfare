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

### Requirement: Every pushed entry carries a stable client reference

Each entry SHALL carry a client reference that is assigned when the entry is logged and never
changes, so a retried push is the same push. Entries logged before this change SHALL derive their
reference from the row's identity deterministically, not from a fresh identifier.

#### Scenario: pushing the same batch twice

- **WHEN** a batch is pushed, its response is lost, and the identical batch is pushed again
- **THEN** the second push is answered with the first push's refs reported as already present
- **AND** the server's day holds one row per entry, not two

### Requirement: A local delete after a push is propagated

Deleting an entry that was already pushed SHALL leave a local tombstone, and the next push SHALL
send that reference as a delete so the server does not keep a row the phone no longer shows.

#### Scenario: deleting a synced entry

- **WHEN** the owner deletes an entry that has been pushed and presses `SYNC NOW`
- **THEN** the server no longer lists that entry
- **AND** the tombstone is dropped after the push is accepted, so later pushes do not repeat it

### Requirement: Local-only is the resting state

Every screen SHALL read from the local database alone. A missing, slow or refusing server SHALL
produce one line on the sync row and SHALL NOT produce a dialog, an empty diary, or a blocked
screen, and the pending batch SHALL remain pending.

#### Scenario: server unreachable

- **WHEN** the origin resolves to nothing and `SYNC NOW` is pressed
- **THEN** the diary, water, weight and fasting screens are unchanged
- **AND** the sync row reads that the server is unreachable with the number pending

#### Scenario: refused token

- **WHEN** the server answers 401
- **THEN** the sync row says the token was refused
- **AND** nothing is marked pushed

#### Scenario: a different protocol

- **WHEN** the handshake answers a protocol other than 1
- **THEN** the row names the protocol the server reports
- **AND** no push is attempted

### Requirement: Server targets are labelled and reversible

When the server's state read supplies an active plan, the app SHALL use its four targets and SHALL
label the target row as coming from the server. A local settings change to stats or preset SHALL
return the app to locally computed targets.

#### Scenario: pulling a plan

- **WHEN** the server reports an active plan with targets
- **THEN** the home target line uses those numbers
- **AND** the row says the targets come from the server

#### Scenario: the plan goes away

- **WHEN** the server reports no active plan
- **THEN** the app computes targets locally as before
- **AND** the label returns to the local one

### Requirement: Nothing syncs while the panel is dark

A sync SHALL run only from the explicit control, in the scope that control is pressed in, and SHALL
be cancelled when the app pauses. No ticker, retry loop or background worker SHALL issue sync
requests.

#### Scenario: pressing sync then locking the phone

- **WHEN** `SYNC NOW` is pressed and the app is paused before the response arrives
- **THEN** the request is cancelled
- **AND** nothing is partially marked pushed
