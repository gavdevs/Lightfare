# fasting specification (delta, ui-choice-and-typing)

## ADDED Requirements

### Requirement: The fasting page scrolls instead of squashing

The fasting page SHALL lay its content out at the panel's normal type sizes and spacing and SHALL
scroll when the content exceeds the screen. It SHALL NOT compress type, glyphs, control heights or
spacing to fit one screen.

#### Scenario: opening fasting on a long fast

- **WHEN** the fasting page is opened with an active fast and history
- **THEN** every element keeps the type size used elsewhere in the app
- **AND** the page scrolls to reach the rest

### Requirement: The fasting window is a picker

The fasting page's window choice SHALL open the shared full-page picker listing every preset window by
its label, the current one marked. It SHALL NOT draw a row of small inline options.

#### Scenario: choosing a window

- **WHEN** the window control is tapped
- **THEN** the picker lists the presets, current one marked
- **AND** choosing one starts or keeps the fast on that window and closes the picker
