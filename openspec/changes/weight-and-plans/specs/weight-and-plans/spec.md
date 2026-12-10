## ADDED Requirements

### Requirement: Body weight can be logged once per day

The app MUST allow recording a body weight for the current day, storing kilograms. Recording again on the same day MUST replace that day's value rather than adding a point.

#### Scenario: First weigh-in

- **WHEN** the user saves 182.4 lb today
- **THEN** today holds 82.7 kg and the home weight section shows 182.4 lb

#### Scenario: Correction

- **WHEN** the user saves a different weight later the same day
- **THEN** the earlier value is replaced and the history still has one point for today

### Requirement: Weight progress is visible on home

The home panel MUST show the latest weight, the change against the most recent weigh-in at least seven days older, a thirty-day line, and the goal weight as a rule. With fewer than two points it MUST show no line and no change value.

#### Scenario: Trend

- **WHEN** the last seven days include 183.3 lb and today is 182.4 lb
- **THEN** the section reads the current weight and a 0.9 lb decrease
- **AND** the thirty-day line plots the recorded points

#### Scenario: One point only

- **WHEN** only today has a weigh-in
- **THEN** the section shows the value with no delta and no line

### Requirement: Height is entered in feet and inches in the US system

In imperial units the app MUST display height as feet and inches and MUST accept feet 3–7 with inches 0–11, storing centimetres. Metric keeps a centimetre field. Both MUST round-trip.

#### Scenario: Round trip

- **WHEN** the user enters 5 ft 10 in
- **THEN** 180 cm is stored and 5 ft 10 in is displayed

### Requirement: A custom macro plan

The plan list MUST offer balanced, high protein, keto, Mediterranean and custom. Custom MUST accept protein, carbohydrate and fat percentages that total exactly 100 and MUST refuse to save anything else. Kilocalories MUST remain the figure derived from the user's body data and goal rate, independent of the split.

#### Scenario: Custom split accepted

- **WHEN** the user sets 30 protein, 40 carbohydrate and 30 fat
- **THEN** the split is saved and the macro targets follow it

#### Scenario: Invalid split refused

- **WHEN** the percentages total 95
- **THEN** the plan is not saved and the remainder is shown

### Requirement: Goal direction is chosen, never typed

The goal editor MUST offer `LOSE`, `MAINTAIN` and `GAIN` instead of a signed number. Choosing lose or gain MUST reveal a rate the user cycles through (0.5, 1.0, 1.5, 2.0 lb per week, or the metric equivalent), and the stored rate MUST take its sign from the chosen direction. `MAINTAIN` MUST hide the rate and set targets to maintenance. No field may require the user to type a minus sign.

#### Scenario: Losing weight

- **WHEN** the user chooses LOSE and 1.5 lb per week
- **THEN** the stored rate is negative 0.68 kg per week
- **AND** the displayed rate reads 1.5 LB/WEEK with the direction shown as lose

#### Scenario: Maintain

- **WHEN** the user chooses MAINTAIN
- **THEN** no rate is adjustable and the calorie target equals maintenance

### Requirement: The search surface credits its food source

The add screen MUST display a provider credit matching the active food source: `FAT SECRET` when the Fat Secret source is selected, `USDA FOODDATA CENTRAL` while the bundled catalogue is active. The credit MUST NOT name a provider whose data is not being shown.

#### Scenario: Bundled catalogue

- **WHEN** the active source is the bundled catalogue
- **THEN** the add screen shows the USDA credit and not the Fat Secret credit

#### Scenario: Fat Secret selected

- **WHEN** the owner selects the Fat Secret source
- **THEN** the add screen shows the Fat Secret credit
