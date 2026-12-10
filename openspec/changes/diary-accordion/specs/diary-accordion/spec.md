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

### Requirement: An entry opens its food detail

Selecting an entry inside an expanded meal MUST open the food detail for that entry, where the amount can be edited. There MUST NOT be a separate meal screen between the diary and the entry.

#### Scenario: Two taps to the detail

- **WHEN** the user expands snacks and selects Natural Creamy Peanut Butter
- **THEN** the food detail opens for that entry

### Requirement: Meal actions live on the meal row

Skipping a meal and copying a meal forward MUST be reachable from the expanded meal itself, since the separate meal screen no longer exists.

#### Scenario: Copy from the diary

- **WHEN** the user expands yesterday's dinner
- **THEN** a copy action is available there and copies that meal forward
