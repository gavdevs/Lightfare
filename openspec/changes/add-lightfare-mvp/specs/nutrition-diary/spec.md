## ADDED Requirements

### Requirement: Offline food data

The tool SHALL ship a read-only food database inside the APK and SHALL answer every search from that
database, with no network request in v1.

#### Scenario: Airplane mode

- **WHEN** the device has no connectivity
- **THEN** search, barcode lookup, logging, day totals, export and import all work, and no request is attempted

#### Scenario: Unreported nutrient

- **WHEN** a food in the database does not report a nutrient
- **THEN** the value is stored and displayed as unknown, never as zero

### Requirement: Canonical units

The tool SHALL store every quantity in grams or millilitres and SHALL convert to the display unit only
at render time, through a single units module with deterministic factors.

#### Scenario: Unit switch does not mutate data

- **WHEN** an entry logged as 100 g is displayed in ounces and the user switches back to grams
- **THEN** the stored value is unchanged and both displays derive from the same 100 g

#### Scenario: Imperial setting

- **WHEN** the user selects imperial units
- **THEN** weight displays in lb, volumes in fl oz, and the underlying records keep metric quantities

### Requirement: Daily targets

The tool SHALL derive the calorie goal from body statistics, activity level, goal weight and goal rate
using a documented formula, and SHALL derive macro targets from the selected diet preset.

#### Scenario: Goal recomputes on change

- **WHEN** the user changes weight, activity or goal rate in settings
- **THEN** the calorie and macro targets recompute immediately and are shown as grams per day

#### Scenario: Keto ceiling

- **WHEN** the keto preset is selected
- **THEN** the tool sets a macro split and a net-carbohydrate ceiling of 30 g per day, and reports whether today is under it

### Requirement: Home summary

The Home screen SHALL show, in one scrolling column, calories remaining, protein/carbohydrate/fat
progress, a micronutrient list, water progress and the current fast. Sections are separated by a
hairline and spaced to be read at arm's length; the column scrolls rather than compressing a section
to fit the panel.

#### Scenario: Micros ranked by achievement

- **WHEN** the user opens Home
- **THEN** micronutrients are ordered by percentage of daily value achieved, with unknown values last

#### Scenario: A long day scrolls

- **WHEN** the sections do not fit the panel at their reading size
- **THEN** the column scrolls and no section shrinks its type, drops its caption, or truncates a
  value to make the others fit

### Requirement: Meal diary and day navigation

The tool SHALL show a day as four meals — breakfast, lunch, dinner and snacks — each listing its
entries with serving, unit and calories, and SHALL allow moving to the previous and next day.

#### Scenario: Empty meal is visible

- **WHEN** nothing has been logged to snacks
- **THEN** the snacks section still renders with its add action

#### Scenario: Previous day is read-only by default

- **WHEN** the user navigates to a past day
- **THEN** they can view it and copy from it; adding food happens on the current day only

### Requirement: Copy forward

The tool SHALL copy a single meal or a whole day from any previous day into the current day, with a
confirmation step, and SHALL create independent copies rather than references.

#### Scenario: Copy yesterday's dinner

- **WHEN** the user copies dinner from yesterday to today
- **THEN** today's dinner contains entries with the same foods, servings and units, and editing them does not change yesterday

### Requirement: Add food

The tool SHALL let the user add a food to a meal by searching the bundled database, by scanning a
barcode, or by entering a custom food, and SHALL then let them choose a serving amount and unit before
saving.

#### Scenario: Unknown barcode

- **WHEN** a scanned barcode is not known locally
- **THEN** the tool offers to link the code to a chosen food and remembers the pairing on this device

#### Scenario: Custom food

- **WHEN** the user creates a custom food
- **THEN** it is available to search immediately and can be exported with the rest of the data

### Requirement: Water tracking

The tool SHALL record water intake in the configured unit against a daily goal and SHALL show progress
on Home.

#### Scenario: Quick add

- **WHEN** the user presses the water line
- **THEN** one glass in the configured unit is added and the total updates without leaving Home

### Requirement: Intermittent fasting

The tool SHALL track a fasting window started and stopped by the user, with presets of 16:8, 18:6,
20:4 and a custom window, and SHALL derive elapsed and remaining time from stored timestamps.

#### Scenario: Survives restart

- **WHEN** a fast is started and the tool is closed and reopened
- **THEN** the elapsed time reflects the original start timestamp

### Requirement: Settings

The tool SHALL persist unit system, height, weight, age, sex, activity level, goal weight, goal rate,
diet preset, water goal and fasting preset, and SHALL apply them without a restart.

#### Scenario: One place for units

- **WHEN** the unit system changes
- **THEN** every screen reflects it on next render, including previously logged entries

### Requirement: Export and import

The tool SHALL export all user data as a single versioned JSON document through the SDK's file sharing
and SHALL import such a document additively, reporting what was added.

#### Scenario: Round trip

- **WHEN** the user exports, clears local data and imports the same file
- **THEN** day totals and settings match the original and the import reports entry counts

### Requirement: Light form

The tool SHALL use square corners, a black field with white and grey type, hairline separators and
wheel-first lists, and SHALL NOT use Material 3 components, cards or rounded corners.

#### Scenario: No chrome

- **WHEN** any screen is reviewed
- **THEN** it contains no Material 3 widget, no corner radius and no icon where a word is legible
