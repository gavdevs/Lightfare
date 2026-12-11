# typography specification (delta, food-detail-unified)

## ADDED Requirements

### Requirement: Six type roles, one SDK variant each

The app SHALL define exactly six type roles in one place, `ui/Typography.kt`, each mapping to one name
the SDK already provides, and a call site SHALL name a role rather than a variant.

#### Scenario: reading the type map

- **WHEN** `ui/Typography.kt` is read
- **THEN** it names six roles with these variants: `HERO` = `Subtitle`, `TITLE` = `Heading`,
  `ITEM` = `Copy`, `BODY` = `Fine`, `KICKER` = `Detail`, `CAPTION` = `Superfine`

### Requirement: What each role is for

`HERO` SHALL be the one big number on a screen, `TITLE` a food's name or a panel's title, `ITEM` a
picker option, quick-add label, meal name, settings value or the amount, `BODY` a row label with its
value and every table cell, `KICKER` a section label, and `CAPTION` an equivalent, a source credit or a
database caveat.

#### Scenario: a value row

- **WHEN** a row shows a label with a value beside it
- **THEN** both use `BODY`

### Requirement: No variant outside the map

No hand-picked `LightTextVariant` SHALL remain outside `ui/Typography.kt`. `Title`, `Paragraph`,
`ParagraphWide`, `Subheading` and `Micro` SHALL NOT be used at all.

#### Scenario: the guard

- **WHEN** `grep -rn LightTextVariant tool/src/main/kotlin` is run
- **THEN** only `ui/Typography.kt` matches

### Requirement: A value is never larger than its label

Where a label and its value sit on one row, both SHALL use the same role, so the value never outranks
its own label.

#### Scenario: a settings row

- **WHEN** `UNIT SYSTEM / IMPERIAL` is drawn
- **THEN** both sides use `BODY`
- **AND** the value is not a larger size than the label

#### Scenario: a nutrient row

- **WHEN** a nutrient row is drawn
- **THEN** the nutrient's name, its amount and its percentage all use `BODY`

### Requirement: Numbers are set in tabular figures

Every numeric value SHALL be drawn with the SDK's tabular figure setting (`monospace = true`), so
columns of numbers align down a table and a changing figure does not shift its neighbours.

#### Scenario: the nutrient table

- **WHEN** the per-100 g table is drawn
- **THEN** its amount column and its percentage column align vertically

### Requirement: A row's type does not change with its state

A row's type role SHALL depend on what the row is, never on whether it is selected, suggested or
highlighted. State SHALL be carried by ink — brighter for the current thing — and never by size.

#### Scenario: the clock's meal

- **WHEN** quick add opens with one meal suggested by the clock
- **THEN** that row's label is the same size as the others
- **AND** only its colour differs

### Requirement: Kickers are the only grey caps

Uppercase SHALL be reserved for `KICKER` and for labels the copy already carries in caps, and a
`KICKER` SHALL be the only grey caps that names a section — row labels and nutrient names are `BODY`
and may be caps too. Tracking is the SDK's, not the app's: of the six roles only `BODY` (`Fine`) carries
letter spacing; `KICKER` (`Detail`) and `ITEM` (`Copy`) carry none. The app SHALL NOT set tracking
anywhere, because a letter-spacing literal is a size the map forbids.

#### Scenario: a section label

- **WHEN** `AMOUNT` or `MACROS` is drawn
- **THEN** it is grey, uppercase and the only such label in its block
