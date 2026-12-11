# settings specification (delta, self-hosted-sync)

## ADDED Requirements

### Requirement: Settings carries one self-hosted sync section

Settings SHALL show a `SELF-HOSTED SYNC` section after `FAT SECRET SEARCH` and before `EXPORT JSON`
with three rows: `SERVER` (the stored origin, or `NOT SET`), `SYNC` (`ON`/`OFF`), and a status row
that carries the last result in one line. Pressing `SERVER` SHALL open the origin entry.

#### Scenario: no origin stored

- **WHEN** Settings opens with no origin stored
- **THEN** `SERVER` reads `NOT SET` and the status row reads `OFF`

#### Scenario: after a successful push

- **WHEN** a push is accepted and Settings is opened
- **THEN** the status row reads the day of the last successful push
- **AND** `SERVER` reads the stored origin

### Requirement: The disclosure reuses the existing panel shape

The sync disclosure SHALL use the same panel shape, line rhythm and single confirming control as the
Fat Secret disclosure, so the two opt-ins read as the same kind of promise rather than two designs.

#### Scenario: comparing the two panels

- **WHEN** either disclosure is open
- **THEN** both carry a heading, one line per item that leaves, one line for what never leaves, and
  one confirming control at the same position
