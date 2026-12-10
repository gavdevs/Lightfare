# add-food specification (delta, ui-round-4)

## ADDED Requirements

### Requirement: No explanation copy for the preselected meal

The add-food panel SHALL NOT explain why a meal is preselected. The `SUGGESTED` tag and the
`PRESELECTED FROM THE CLOCK` line SHALL be removed from the layout, not hidden behind a flag. The meal is
still chosen by the clock and can still be changed.

#### Scenario: opening quick add

- **WHEN** the quick-add panel opens
- **THEN** the meal implied by the clock is preselected
- **AND** no text explains that the choice came from the time of day
- **AND** the four meals and the weight row are the panel's rows
