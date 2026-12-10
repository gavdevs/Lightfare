## ADDED Requirements

### Requirement: Fasting is off until the user turns it on

A new install MUST have fasting disabled. The home panel MUST NOT render a fasting section, fasting action or fasting clock while fasting is disabled. Enabling fasting MUST NOT start a fast.

#### Scenario: Fresh install has no fasting

- **WHEN** the app is opened on a fresh install
- **THEN** the home panel contains no fasting section
- **AND** no fast is running

#### Scenario: Enabling shows the section

- **WHEN** the user enables fasting in settings
- **THEN** the home panel shows the fasting section with a start action
- **AND** no fast is running until the user starts one

### Requirement: The user chooses the fasting window

Settings MUST offer window choices of 12:12, 14:10, 16:8, 18:6 and 20:4 plus a custom length of 1 to 23 hours. The chosen window MUST drive the elapsed-versus-target display and the alert time.

#### Scenario: Choosing a window

- **WHEN** the user selects 14:10
- **THEN** the fasting section and any alert use 14 hours
- **AND** the choice survives a restart

### Requirement: Alert when the fasting window completes

When a fast starts and fasting is enabled, the app MUST schedule one notification that fires exactly when the chosen window completes. Ending the fast early, disabling fasting, or changing the window MUST cancel or reschedule it. Delivering the alert MUST NOT end the fast by itself.

#### Scenario: Alert fires at the window

- **WHEN** a fast starts at 20:00 with a 16 hour window
- **THEN** a notification is scheduled for 12:00 the next day
- **AND** it is the only alert for that fast

#### Scenario: Early end cancels

- **WHEN** the user ends the fast before the window completes
- **THEN** the scheduled alert is cancelled

#### Scenario: Alert does not stop the clock

- **WHEN** the completion notification fires and the user has not ended the fast
- **THEN** the fast is still open and the elapsed time keeps counting

#### Scenario: Permission refused still fasts

- **WHEN** notification permission is not granted
- **THEN** starting and ending a fast still work
- **AND** settings states that alerts are off

### Requirement: The user can set a custom net-carb ceiling

Settings MUST accept a custom daily net-carb ceiling between 1 and 200 grams. When set, it MUST override the ceiling implied by the diet preset. When unset, the preset default applies, which is 30 g for keto and none for the other presets.

#### Scenario: Custom ceiling wins

- **WHEN** the diet preset is keto (30 g) and the user sets 45 g
- **THEN** the home net-carb line compares against 45 g

#### Scenario: No ceiling

- **WHEN** the preset is balanced and no custom ceiling is set
- **THEN** the home panel shows the net-carb value without an over/under comparison

### Requirement: Settings and backups carry the new fields

The settings record MUST persist fasting enabled, the chosen window and the custom ceiling, and a versioned backup MUST restore all three. A backup written before this change MUST still import, defaulting fasting to disabled.

#### Scenario: Round trip

- **WHEN** a user exports a backup with fasting enabled at 18 h and a 45 g ceiling, wipes data and imports it
- **THEN** all three settings are restored

#### Scenario: Old backup imports

- **WHEN** a backup file without the new fields is imported
- **THEN** the import succeeds and fasting is disabled
