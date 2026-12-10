# agent fork specification (delta)

## ADDED Requirements

### Requirement: Two builds from one repository

The repository SHALL produce two builds that differ only in network and plan surfaces: the clean app and the
agent build. They SHALL share one UI, one domain layer and one database schema, so a UI change reaches both
by merging the agent branch forward.

The clean app SHALL keep its current network rule — Fat Secret as the only host, no accounts, no telemetry.
The agent build SHALL NOT be submitted to the Light Tool Library.

#### Scenario: a UI change reaches both builds

- **WHEN** a change lands on the clean app's branch
- **THEN** merging that branch into the agent branch is sufficient to bring the change to the agent build
- **AND** no file is forked into two implementations solely to carry the difference

#### Scenario: the clean app stays submittable

- **WHEN** the clean build is inspected
- **THEN** its manifest declares no permission and no host beyond what Fat Secret needs
- **AND** no token, key or account is required to use it

### Requirement: The phone calls the API, not MCP

The agent build SHALL exchange data with the owner's HealthForge API over HTTPS with a bearer token, and SHALL
NOT speak MCP from the device. MCP remains the surface chat agents use.

#### Scenario: adding a food from chat

- **WHEN** the owner tells an agent to add a food to today
- **THEN** the agent writes it through the server
- **AND** the agent build sees it on its next sync without the phone having to speak MCP

#### Scenario: the token is not in the repository

- **WHEN** the agent build is configured
- **THEN** its token is injected at build time from a file outside the repository
- **AND** no credential-shaped literal appears in the tree

### Requirement: The agent build carries the plan, the clean app does not

In the agent build the diary's day SHALL show the active nutrition plan from the server, selectable in place
of the plain meal header, and entries SHALL be groupable against that plan. The clean app SHALL show meals
and nothing about a plan, and neither build SHALL show workout information.

#### Scenario: opening the diary in the agent build

- **WHEN** the agent build opens the diary on a day with an active plan
- **THEN** the plan is reachable from the day's header as a selector
- **AND** no workout content is drawn anywhere in the app

#### Scenario: opening the diary in the clean app

- **WHEN** the clean app opens the diary
- **THEN** the meals are listed exactly as they are today
- **AND** no plan selector and no plan text appear
