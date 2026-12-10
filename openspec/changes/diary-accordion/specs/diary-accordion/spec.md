## ADDED Requirements

### Requirement: Diary meals expand in place

Each diary meal MUST be a collapsed row showing its name, item count and calories, and selecting the row MUST expand it to list its entries in place and collapse it again on a second selection. Meals MUST be separated by at least two grid units. A diary MUST open with every meal collapsed.

#### Scenario: Expanding lunch

- **WHEN** the user selects the lunch row
- **THEN** lunch's entries appear beneath it
- **AND** selecting the row again hides them

#### Scenario: Empty meal expanded

- **WHEN** the user expands a meal with no entries
- **THEN** it reads `EMPTY`, or `SKIPPED` when the meal is marked skipped

### Requirement: Each meal row can add food

Every meal row MUST carry its own add control that opens the add-food flow bound to that meal. The add control MUST NOT also toggle the accordion.

#### Scenario: Adding from the diary

- **WHEN** the user selects the add control on the dinner row
- **THEN** the add screen opens with dinner as the target
- **AND** the lunch accordion state is unchanged

### Requirement: The diary opens with the day bar, not a page title

The diary MUST NOT render a page title. The day bar — the date with a chevron on each side to move between days — MUST sit at the very top of the panel, directly under the header band, so the day being viewed is the first thing on the page.

#### Scenario: Top of the diary

- **WHEN** the user opens the diary
- **THEN** the first thing under the chrome is the day bar with both chevrons
- **AND** no `DIARY` title appears above it

### Requirement: A meal row signals that it expands

Each meal row MUST carry a disclosure chevron at the end of the row, pointing down while collapsed and up while expanded, and MUST carry a content description that names the meal and its state (for example `Lunch, collapsed, expand`).

#### Scenario: Collapsed row

- **WHEN** the diary opens with meals collapsed
- **THEN** each meal row shows a down chevron

#### Scenario: Expanded row

- **WHEN** the user expands lunch
- **THEN** lunch's chevron points up and its entries are visible beneath the row

### Requirement: An entry opens its food detail

Selecting an entry inside an expanded meal MUST open the food detail for that entry, where the amount can be edited. There MUST NOT be a separate meal screen between the diary and the entry.

#### Scenario: Two taps to the detail

- **WHEN** the user expands snacks and selects Natural Creamy Peanut Butter
- **THEN** the food detail opens for that entry

### Requirement: Meal actions live on the meal row

Skipping a meal MUST remain reachable from the expanded meal itself, since the separate meal screen no longer exists. Copying MUST be reached through the meal row's action chooser, which MUST name the source day and MUST be disabled when that day has nothing in the meal.

#### Scenario: Skip from the open meal

- **WHEN** the user expands dinner
- **THEN** `SKIP` (or `UNSKIP`) is available on the expanded meal
- **AND** no separate copy text link appears in the expanded list

#### Scenario: Copy a meal forward

- **WHEN** the user selects the action control on today's lunch row
- **THEN** the chooser offers `ADD FOOD`, `COPY FROM YESTERDAY` naming the previous day and its lunch item count, and `CANCEL`
- **AND** choosing copy shows the source meal and item count and waits for confirmation before writing

### Requirement: No page-level copy bar

The diary MUST NOT reserve a bar or button for `COPY` at page level. The meal row's action control MUST offer both adding food to that meal and copying the previous day's meal into it (for example `COPY FROM YESTERDAY`), so copying is a per-meal decision. The copy choice MUST be disabled when the previous day has nothing for that meal. The sticky footer remains the only global chrome on the page.

#### Scenario: The row action offers both

- **WHEN** the user selects the action control on the lunch row
- **THEN** the choices include adding food and copying yesterday's lunch
- **AND** no separate copy button exists at the bottom of the diary

#### Scenario: Nothing to copy

- **WHEN** yesterday has no breakfast entries
- **THEN** `COPY FROM YESTERDAY` stays visible but cannot be selected

#### Scenario: Copy target is explicit

- **WHEN** the user chooses copy on a meal
- **THEN** the source meal and day are named before anything is written
