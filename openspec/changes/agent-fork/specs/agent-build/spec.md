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

### Requirement: The app is a client of the MCP's database

The agent build SHALL read and write the same HealthForge database the MCP tools use, through the same
services and validation, and SHALL NOT keep a second source of truth.

#### Scenario: two clients, one row

- **WHEN** an entry is written by either client
- **THEN** the other client sees that same row
- **AND** neither client holds a copy that could disagree

### Requirement: The phone does not speak MCP

The transport to the phone SHALL be authenticated HTTPS built on the existing data layer. MCP SHALL remain
the surface chat agents use, and the agent build's local database SHALL be a cache keyed by the server's row
identity.

#### Scenario: an agent logs a food

- **WHEN** an agent logs a food through the MCP tool for today
- **THEN** the agent build shows that entry for today when it next syncs
- **AND** the entry carries the server's row identity, not a second local one

#### Scenario: the phone logs a food while an agent is reading

- **WHEN** a food is logged in the agent build
- **THEN** it is written to the HealthForge database through the same validation the MCP tool uses
- **AND** the day summary an agent asks for includes it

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
