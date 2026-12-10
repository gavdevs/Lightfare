# add-food specification (delta)

## ADDED Requirements

### Requirement: No explanation copy for the preselected meal

The add-food panel SHALL NOT explain why a meal is preselected. The `SUGGESTED` tag and the
`PRESELECTED FROM THE CLOCK` line SHALL be removed. The determination itself SHALL remain: the meal is
still chosen by the clock, and the user can change it.

#### Scenario: opening add food in the afternoon

- **WHEN** the add-food panel opens and the clock implies snacks
- **THEN** snacks is preselected
- **AND** no text explains that the choice came from the time of day
- **AND** another meal can still be chosen
