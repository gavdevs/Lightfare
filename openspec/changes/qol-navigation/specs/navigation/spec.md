## ADDED Requirements

### Requirement: Every panel has a visible exit

Each panel (home, diary, meal, add, settings, fast, copy, entry edit) MUST show a persistent three-slot footer in the same place, and the left slot MUST perform a back action that returns to the panel the user came from. It MUST read `HOME` only at the root, and MUST NOT be implemented as a jump to a fixed destination. No screen may depend on a system back button or gesture to be escapable.

#### Scenario: Leaving the diary

- **WHEN** the user is on the diary and selects the left footer slot
- **THEN** the home panel is shown
- **AND** no system gesture was required

#### Scenario: Footer exists everywhere

- **WHEN** any panel is rendered
- **THEN** the footer is present with the left slot reading `BACK`, or `HOME` when the panel is home

#### Scenario: Back returns to the previous panel

- **WHEN** the user goes home → diary → food detail and presses the footer back control once
- **THEN** the diary is shown, not home
- **AND** pressing it again returns to home, where the slot then reads `HOME`

### Requirement: Back lives in one place

The back affordance MUST occupy the same slot, at the same size, on every panel: the footer's left position. Panel-specific actions (`SAVE`, `COPY`, `CLEAR DATA`, `EXPORT`) MUST NOT occupy that slot or move the footer; they belong above the footer or as rows in the panel. A second back control MUST NOT appear anywhere else on screen.

#### Scenario: Same place on every screen

- **WHEN** the user moves between home, diary, add, settings and the weight screen
- **THEN** the back control is at the identical position and size each time


### Requirement: Footer and header are icon-only

The footer and the header MUST use glyphs, not words: settings, fasting and diary each render as one icon with no text label, and the centre action stays a circled plus. Icons MUST come from `LightIcons` where a glyph exists (`BACK`, `FAST`, `LIST`, `SETTINGS`) and from the tool's local one-unit-stroke glyphs otherwise. Footer height MUST NOT exceed four grid units including the centre circle, and the header MUST NOT exceed three.

#### Scenario: No text in the footer

- **WHEN** the footer is rendered on any panel
- **THEN** it contains icons only, with no word labels
- **AND** its height is at most four grid units

#### Scenario: Settings is a glyph

- **WHEN** the header is rendered
- **THEN** settings appears as the gear icon, not the word `SETTINGS`

### Requirement: Icons keep a spoken name

Every icon-only control MUST carry a content description equal to its action (`Back`, `Home`, `Add food`, `Diary`, `Fasting`, `Settings`) so that tests and accessibility can identify it without pixels.

#### Scenario: Described controls

- **WHEN** the footer and header are rendered
- **THEN** each icon exposes a content description naming its action

### Requirement: Centre quick-add action

The footer MUST show a circled plus action in the centre on every panel. Selecting it MUST open the add-food flow with a meal picker offering breakfast, lunch, dinner and snacks, preselecting the meal implied by the current time (04–10 breakfast, 10–15 lunch, 15–21 dinner, otherwise snacks). The saved entry MUST land in the chosen meal and the flow MUST return to the panel it was opened from.

#### Scenario: Quick add from home

- **WHEN** the user selects the circled plus on the home panel at 12:30 and chooses lunch
- **THEN** the add screen opens with lunch as the target
- **AND** a saved food appears in that day's lunch
- **AND** the user returns to the home panel

#### Scenario: Meal already known

- **WHEN** the user uses the add action inside a diary meal
- **THEN** no meal picker is shown and the entry goes to that meal

### Requirement: A meal can be skipped

The diary MUST allow marking a meal skipped for a given day, and clearing that mark. A skipped meal MUST render `SKIPPED`, MUST keep any entries it already holds, and MUST NOT alter day totals.

#### Scenario: Skip and unskip

- **WHEN** the user marks lunch skipped
- **THEN** lunch reads `SKIPPED`
- **AND** any lunch entries remain listed and still count in the day totals
- **AND** clearing the mark removes `SKIPPED`

#### Scenario: Empty versus skipped

- **WHEN** a meal has no entries and was never skipped
- **THEN** it reads `EMPTY`
- **AND** it does not read `SKIPPED`

### Requirement: Panel-only actions sit in the content, never pinned

Destructive or occasional panel actions — `CLEAR DATA`, `EXPORT`, `SAVE` — MUST be the last rows of the panel's scroll content on the panel's own background, not pinned to the bottom of the screen. Only the footer chrome is sticky. A pinned destructive control MUST NOT consume fixed vertical space on a panel the user rarely visits for that action.

#### Scenario: Settings clear data

- **WHEN** the settings panel is opened
- **THEN** `CLEAR DATA` scrolls with the rest of the rows as the last item
- **AND** it is not pinned above the footer

### Requirement: Inputs span the content width

A text input in a panel MUST span the panel's full content width, sharing its left and right edges with the panel's body text and dividers. It MUST NOT be rendered as a narrower inset box.

#### Scenario: Search field

- **WHEN** the add panel is rendered
- **THEN** the search field's left and right edges align with the panel's hairlines and body text
- **AND** there is no wider margin on either side of the field
