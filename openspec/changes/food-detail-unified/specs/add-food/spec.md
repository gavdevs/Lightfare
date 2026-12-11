# add-food specification (delta, food-detail-unified)

## ADDED Requirements

### Requirement: Search spends its width on results

The search screen SHALL NOT draw a barcode control beside, above or below the query field while a
query is present. The field and the result list SHALL have that space: the list SHALL start directly
under the field.

#### Scenario: typing a query

- **WHEN** a query is typed into the search field
- **THEN** no barcode control is visible on that screen
- **AND** the result list begins under the field

### Requirement: An empty query offers the barcode

With the query empty, the search screen SHALL offer barcode scanning as its own row below the field.
Tapping it SHALL open the scanner. With a query present that row SHALL be gone.

#### Scenario: clearing the field

- **WHEN** the query is cleared
- **THEN** a barcode row appears below the field
- **AND** tapping it opens the scanner

#### Scenario: returning from the scanner

- **WHEN** a barcode resolves to a food
- **THEN** that food's panel opens with an add action
- **AND** the search screen's query stays as it was

### Requirement: The add flow lands on its food panel

Choosing a food from search, or from the barcode scanner, SHALL open that food's panel with the meal
the flow was started for as its target, and the panel's add action SHALL store the entry in that meal.
Whether that panel is the same composable the diary opens is `food-screen-unified`'s requirement, not
this one's: today the add flow draws its own panel.

#### Scenario: adding from search

- **WHEN** a result is tapped
- **THEN** the food's panel opens with an add action
- **AND** the add action stores the entry in the target meal

#### Scenario: adding from a barcode

- **WHEN** a barcode resolves to a food
- **THEN** the same panel opens with the same add action
