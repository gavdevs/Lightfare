# home specification (delta, ui-round-4)

## REMOVED Requirements

### Requirement: Home carries a fasting section

Fasting is no longer a home section or a home control. The requirement is withdrawn in full: home shows
no fasting timer, no fasting section, and no fasting button.

## ADDED Requirements

### Requirement: Macro percentages are drawn below the bar

The segmented macro-energy bar SHALL contain no text. Each macro's percentage of macro energy SHALL be
drawn beneath the bar, centred under that macro's own segment, at `Detail` size, lightened. A macro with
no share SHALL print nothing. The caption `SHARE OF MACRO ENERGY` SHALL NOT be drawn.

The labels SHALL be laid out at full text height: a label whose measured height is smaller than one line
of `Detail` is a defect, and a label that lands under the footer is a defect.

#### Scenario: all three macros present

- **WHEN** the day has protein, carbohydrate and fat
- **THEN** the bar is three plain segments
- **AND** beneath it three percentages sit centred under their respective segments, in the same order
- **AND** no percentage is printed inside a segment
- **AND** each label measures at least one line of `Detail` in height and is fully on screen

#### Scenario: one macro absent

- **WHEN** a macro has no share of the day's macro energy
- **THEN** its segment and its label are both absent
- **AND** the remaining labels stay centred under their own segments

### Requirement: Home keeps the approved rhythm

Section kickers SHALL be `Detail` and lightened. Macro values SHALL be `Paragraph`. Rows inside a section
SHALL be separated by 0.6 grid units, and a section header SHALL sit 0.4 grid units above its first row.
Section boundaries SHALL carry two grid units. No element SHALL shrink or tighten to avoid the fold.

#### Scenario: reading home

- **WHEN** the panel draws with a full day of data
- **THEN** no text is smaller than `Detail`
- **AND** the gaps match the values above, measured in pixels from a UI dump
- **AND** content below the fold is reached by scrolling, never by shrinking

### Requirement: Micronutrient rows get extra air

The micronutrient list SHALL be spaced more generously than the macro block: one full grid unit between
micronutrient rows, and 0.6 grid units from the section header to the first row. Each row's own content
keeps its size; only the separation grows. The list SHALL still scroll, and no row may be dropped to make
the list fit.

#### Scenario: twelve tracked micronutrients

- **WHEN** the panel draws the micronutrient list
- **THEN** consecutive rows are separated by one grid unit
- **AND** the header sits 0.6 units above the first row
- **AND** rows below the fold are reached by scrolling

### Requirement: Footer height is fixed and small
The footer SHALL use glyph boxes smaller than the approved round's previous size and SHALL keep one grid
unit of stroke weight. Its total height SHALL NOT change when the left slot's glyph changes between the
alarm and the back control.

#### Scenario: switching the left glyph

- **WHEN** the left slot changes from the alarm glyph to back
- **THEN** the bar's height stays identical
- **AND** no glyph exceeds the box

### Requirement: Section anchors and meal rows draw local glyphs

Every home section header SHALL carry a one-unit local glyph on its leading edge, centred with the
kicker and never changing the header's height: flame (remaining calories), leaf (macros), water drop
(water), star (micronutrients), seven-day chart (week). Diary and quick-add meal rows SHALL carry a
one-unit glyph beside the meal name for breakfast, lunch, dinner and snacks, inside the row's height.

#### Scenario: reading home and the diary

- **WHEN** home, the diary or quick add draws
- **THEN** each section header and meal row shows its glyph
- **AND** no header or row is taller than it was without its glyph

### Requirement: Local glyphs share one stroke and clear accessibility roles

Local glyphs SHALL use one stroke family: one weight, square caps, mitred joins, no fills. Decorative
glyphs SHALL be hidden from accessibility services; a glyph that is a control's only label SHALL carry
a content description.

#### Scenario: a glyph beside a label

- **WHEN** a screen reader traverses a header or meal row
- **THEN** the decorative glyph is not announced
- **AND** the row's text remains the label
