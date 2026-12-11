# food search specification (delta, search-order)

## ADDED Requirements

### Requirement: One merged list, ordered by trust

A food search SHALL merge every available source into one list and order it: the owner's own foods first,
then Fat Secret, then the bundled catalogue. Within a source the source's own relevance order SHALL be
preserved, and no source SHALL replace another.

Each row SHALL name its own source. Duplicates — same name and brand from two sources — SHALL appear once,
keeping the higher-trust source's row.

#### Scenario: searching a term all three sources know

- **WHEN** the owner searches a term that his own foods, Fat Secret and the bundled catalogue all match
- **THEN** his own matches appear first, Fat Secret's next, the bundled ones last
- **AND** each row carries the credit of the source it came from
- **AND** no term appears twice from two sources

#### Scenario: Fat Secret is unavailable

- **WHEN** the Fat Secret call fails or the build has no credentials
- **THEN** the owner's own foods and the bundled catalogue are still listed, in that order
- **AND** the existing notice explains why Fat Secret is missing from the list

#### Scenario: Fat Secret returns little

- **WHEN** Fat Secret matches only part of the query
- **THEN** the bundled matches still follow it
- **AND** the list is not truncated to the remote count

### Requirement: Fat Secret answers barcodes first

A barcode lookup SHALL ask Fat Secret before any other source, then the local barcode map. A code no source
knows SHALL be reported as unknown, with the code shown so the owner can add it by hand.

#### Scenario: scanning a barcode Fat Secret knows

- **WHEN** a code is scanned and Fat Secret has it
- **THEN** Fat Secret's food is shown with its portions
- **AND** no other source is consulted

#### Scenario: scanning a code only the local map knows

- **WHEN** Fat Secret does not have the code but the local map does
- **THEN** the locally linked food is shown
- **AND** the row is credited as the owner's own food

#### Scenario: scanning an unknown code

- **WHEN** no source knows the code
- **THEN** the screen says the code is unknown
- **AND** the owner can enter the food by hand from there
