# water specification (delta, wheel-and-fasting-off)

## ADDED Requirements

### Requirement: The device wheel changes nothing

The app SHALL NOT handle the device wheel: no wheel event SHALL add, remove or open anything, on any panel.
The wheel belongs to the system — the owner turns it to change screen brightness — and a diary that
intercepts it logs water the owner never asked for.

Water SHALL change only through controls the owner taps, each one naming what it does: the day's water row,
its custom amount, and the containers it offers.

#### Scenario: turning the wheel on home

- **WHEN** the wheel turns in either direction while home is showing
- **THEN** the day's water total is unchanged
- **AND** the wheel is passed to the system, so the screen behaves as it does outside the app

#### Scenario: pressing the wheel

- **WHEN** the wheel is pressed
- **THEN** no panel opens from it
- **AND** the water custom amount is reached only by tapping the water row's own control

#### Scenario: water still changes on purpose

- **WHEN** the owner taps a container or the water row's custom control
- **THEN** the day's water changes by exactly that amount
- **AND** the total is visible immediately
