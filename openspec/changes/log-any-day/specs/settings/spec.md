# settings specification (delta, log-any-day)

## ADDED Requirements

### Requirement: Body weight has one write path

The settings body-weight row SHALL open the weigh-in screen for today rather than editing the value
inline, so that a weight typed into settings and a weight logged from the diary cannot disagree and a
weight can never be stored without being queued for the server. The stored body weight the targets use
SHALL remain the latest weigh-in. The goal-weight row SHALL keep its own editor.

#### Scenario: pressing WEIGHT in settings

- **WHEN** the owner selects `WEIGHT` in settings
- **THEN** the weigh-in screen opens for today, showing the value already stored for today
- **AND** saving it queues the day for the server, exactly as a save from the diary does

#### Scenario: the targets follow the weigh-in

- **WHEN** a weigh-in is saved
- **THEN** the body weight used by the target calculation is that value
- **AND** no separate field has to be kept in step
