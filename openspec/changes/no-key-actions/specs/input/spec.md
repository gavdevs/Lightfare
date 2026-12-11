## ADDED Requirements

### Requirement: The tool handles no hardware keys

No screen in `tool/src/main/kotlin` MUST override `onKeyDown` or `onKeyUp`, and the tool MUST NOT
import `android.view.KeyEvent` or map any scan code, `WHEEL_CCW`/`WHEEL_CW`/`WHEEL_CLICK` label or
other physical control. Key events MUST reach LightOS unmodified.

#### Scenario: No key override survives

- **WHEN** the tool's sources are searched for `onKeyDown`, `onKeyUp` and `KeyEvent`
- **THEN** no match is found under `tool/src/main/kotlin`

#### Scenario: Key-up is not swallowed

- **WHEN** a wheel press is released while any panel is showing
- **THEN** the tool does not consume the event

### Requirement: The wheel changes nothing

Turning the wheel or pressing it MUST NOT change any stored value and MUST NOT open any screen, on
any panel.

#### Scenario: Water is not scrubbed

- **WHEN** the user turns the wheel while home is showing
- **THEN** the day's water total is unchanged
- **AND** no custom-amount editor opens

#### Scenario: Weight is not stepped

- **WHEN** the user turns the wheel on the weight screen
- **THEN** the displayed weight is unchanged

### Requirement: Tapped controls keep their behaviour

Every change the wheel used to make MUST remain available through a control that states what it
does, and tapping it MUST behave exactly as before.

#### Scenario: Water by tap

- **WHEN** the user taps a water container glyph on home
- **THEN** the day's water total moves by that container

#### Scenario: Weight by control or typing

- **WHEN** the user taps `−` or `+` on the weight screen, or types a value
- **THEN** the weight moves by a tenth of the display unit, or takes the typed value
