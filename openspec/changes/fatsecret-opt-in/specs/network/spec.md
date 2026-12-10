# network specification (delta, fatsecret-opt-in)

## ADDED Requirements

### Requirement: Online food search is off unless the owner turns it on

The app SHALL keep one stored setting, `fatSecretEnabled`, and SHALL default it to off on a fresh install
and after a data wipe. While it is off the app SHALL issue no HTTP request for search, food detail or
barcode — the absence of a request is the contract, not a failing request that is ignored.

Barcode SHALL remain unavailable while the setting is off, and SHALL say why rather than reporting no match.

#### Scenario: searching with the setting off

- **WHEN** the owner searches on a fresh install
- **THEN** the rows are the bundled catalogue's only
- **AND** no HTTP request is made
- **AND** the panel carries one line naming the reason, in the same place a provider failure is reported

#### Scenario: scanning a barcode with the setting off

- **WHEN** a barcode is scanned while the setting is off
- **THEN** no request is made
- **AND** the panel says online lookup is off and names Settings as the place to change it

#### Scenario: a food already logged from Fat Secret

- **WHEN** a food fetched from Fat Secret is opened again with the setting off
- **THEN** it reads from the local cache and is editable and loggable as before
- **AND** no request is made

### Requirement: Turning the setting on is a disclosure, not a toggle

The Settings panel SHALL show a row labelled `FAT SECRET SEARCH` carrying `ON` or `OFF`. Pressing it while
it is off SHALL open a disclosure panel rather than change the setting; only that panel's confirming
control SHALL store `fatSecretEnabled = true`, and back SHALL leave it off.

#### Scenario: pressing the row while it is off

- **WHEN** the row is pressed while the setting is off
- **THEN** the disclosure panel opens
- **AND** no request is made and nothing is stored

#### Scenario: confirming the disclosure

- **WHEN** the disclosure's confirming control is pressed
- **THEN** `fatSecretEnabled` is stored as true
- **AND** the row reads `ON` with one line saying search text and barcodes now go to Fat Secret

#### Scenario: turning it off again

- **WHEN** the row is pressed while the setting is on
- **THEN** the setting is stored as false immediately, with no disclosure panel
- **AND** the next search makes no request

### Requirement: The disclosure names everything that leaves the phone

The disclosure panel SHALL name each item that leaves the phone and what it is used for, and SHALL state
what never leaves. It SHALL say that a search sends the words typed, that a barcode lookup sends the code
scanned, and that opening a food sends its id; that those are used only to answer the lookup, by Fat
Secret, a third-party food database; and that meals, weight, fasts, water and history stay in the local
database.

#### Scenario: reading the disclosure

- **WHEN** the panel is open
- **THEN** those statements are visible without scrolling past another control
- **AND** the confirming control carries the words that make the consequence plain

### Requirement: The distributed build carries no Fat Secret credentials

A build intended for distribution SHALL obtain Fat Secret answers from the `api/` proxy, configured
through a `LIGHTFARE_API_URL` build value, and its `BuildConfig` SHALL NOT contain a client id or a client
secret. The credential check in `tool/build.gradle.kts` SHALL apply only to builds that talk to Fat Secret
directly.

#### Scenario: inspecting a distributed build

- **WHEN** `strings` is run over the released APK
- **THEN** neither `FATSECRET_CLIENT_ID` nor `FATSECRET_CLIENT_SECRET` has a value
- **AND** `LIGHTFARE_API_URL` names the proxy
- **AND** the dependency and import gates still pass
