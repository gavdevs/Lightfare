# catalogue specification (delta, asset-parts)

## ADDED Requirements

### Requirement: The shipped catalogue uses only allowlisted asset files

The app SHALL ship its food catalogue under `tool/src/main/assets/foods/` as `parts.json` plus
numbered `.dat` parts. Every shipped asset SHALL use an extension the Tool Library build server
allows, no asset SHALL exceed 5 MiB, and no `.db` file SHALL exist anywhere under
`tool/src/main/assets/`.

`parts.json` SHALL name the logical database file, its total byte count, its whole-file SHA-256, and
each part's name and byte count.

#### Scenario: staging the tool module

- **WHEN** the build server extracts `tool/src/main/assets`
- **THEN** every file has an allowlisted extension and is at most 5 MiB
- **AND** the catalogue is present as `foods/parts.json` and its `.dat` parts

### Requirement: The catalogue is assembled and verified before Room opens it

The app SHALL join the catalogue parts in manifest order into a file it owns, and SHALL verify every
part's length and the whole-file SHA-256 against `parts.json` before handing that file to Room.
Assembly SHALL make no network request, and a half-written or hash-mismatched file SHALL never reach
Room.

#### Scenario: first use on a fresh install

- **WHEN** the food database is opened for the first time
- **THEN** the parts are joined into a file, verified against the manifest, and renamed into place
- **AND** Room opens that file, applying the existing migration where needed

#### Scenario: a part does not match the manifest

- **WHEN** a part's length or the whole-file hash does not match `parts.json`
- **THEN** assembly fails without publishing a database file

### Requirement: A verified catalogue file is reused instead of re-copied

The app SHALL reuse an existing catalogue file when its length and SHA-256 match the manifest. A file
that is missing, short or hash-mismatched SHALL be rebuilt from the parts before Room opens it, and a
failed attempt SHALL leave no partial file in place.

#### Scenario: a later launch

- **WHEN** the verified catalogue file already exists and matches the manifest
- **THEN** it is reused without being re-copied from the parts

#### Scenario: the assembled file is incomplete or corrupt

- **WHEN** the existing catalogue file is shorter than the manifest or hashes differently
- **THEN** it is rebuilt from the parts before Room opens it
- **AND** the failed attempt leaves no partial file in place

### Requirement: Existing databases and migrations survive the new catalogue layout

The existing food database migration SHALL still apply. The user database (`lightfare.db`) SHALL be
untouched. An install upgrading from 0.2.0 SHALL open a food database without crashing whether or not
the old asset-copied database is present.

#### Scenario: upgrading from 0.2.0

- **WHEN** an install that already holds the old asset-copied database starts the new version
- **THEN** the app opens a food database without crashing
- **AND** the user database and its rows are untouched

### Requirement: The converter reproduces the shipped layout

`tools/build-foods-db/build_foods_db.py` SHALL build the same SQLite database as before and SHALL
write the split layout and manifest itself, computing the parts and SHA-256 so the committed layout is
reproducible. Its command line SHALL keep working, and `verify_seed.py` SHALL remain usable against a
joined database path.

#### Scenario: regenerating the catalogue

- **WHEN** the converter runs
- **THEN** it writes `foods.partNN.dat` files of at most 5 MiB and a `parts.json` manifest
- **AND** joining the parts in order reproduces the database byte for byte
- **AND** a temporary join still answers `verify_seed.py` for a known food
