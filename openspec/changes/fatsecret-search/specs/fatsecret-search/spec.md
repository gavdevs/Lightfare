## ADDED Requirements

### Requirement: Food search uses Fat Secret when it can

The add screen MUST search Fat Secret when credentials are configured and the service is reachable, and MUST fall back to the bundled catalogue otherwise. It MUST never block logging because the network is unavailable.

#### Scenario: Online search

- **WHEN** the user searches "peanut butter" with credentials configured on a whitelisted network
- **THEN** results come from Fat Secret
- **AND** the screen credits Fat Secret

#### Scenario: Offline search

- **WHEN** the same search runs with no connectivity
- **THEN** bundled results are shown with an offline notice
- **AND** the user can still log a food

### Requirement: Fat Secret foods carry a full, honest nutrient set

A selected Fat Secret food MUST be fetched in full, its servings offered with grams, and its nutrients mapped into the app's model with absent values left unknown. Net carbohydrate MUST be derived from carbohydrate minus fibre, never taken from the service.

#### Scenario: Missing nutrient

- **WHEN** a Fat Secret food reports no vitamin D
- **THEN** that nutrient is stored and displayed as unknown
- **AND** it is not counted as zero in totals

#### Scenario: Serving in grams

- **WHEN** the user picks the serving "1 serving" that reports 32 g
- **THEN** the entry stores 32 g and the macros scale from the per-100 g values

### Requirement: Logged Fat Secret foods work offline

A food fetched from Fat Secret MUST be stored locally with its nutrients and servings, so an entry that references it renders without a network connection on later days.

#### Scenario: Reopening yesterday offline

- **WHEN** the user opens a diary containing a Fat Secret food with no connectivity
- **THEN** the entry and its nutrient values render normally

### Requirement: Fat Secret data is credited

Wherever Fat Secret results or values are displayed, the app MUST show a Fat Secret credit. Bundled results MUST NOT show a Fat Secret credit.

#### Scenario: Credit follows the data

- **WHEN** the result list mixes Fat Secret and bundled foods
- **THEN** each row's credit matches the source of that row

### Requirement: Credentials stay out of the repository

Fat Secret credentials MUST NOT be committed. They MUST be read at build time from a local file outside the repository, and the build MUST fail with a clear message when that file is absent rather than shipping an app that silently cannot search.

#### Scenario: Missing credentials file

- **WHEN** the project is built without the local credentials file
- **THEN** the build reports what is missing and does not silently produce a build with an empty key

### Requirement: Network failures degrade visibly

A failed Fat Secret call MUST produce a specific, user-visible state distinguishing an offline device, a rejected credential and a network that is not authorised, and MUST fall back to bundled results in every case.

#### Scenario: Unauthorised network

- **WHEN** Fat Secret rejects the request because the source address is not authorised
- **THEN** the app shows that Fat Secret is unavailable on this network
- **AND** bundled results remain usable
