# navigation specification (delta, wheel-and-fasting-off)

## ADDED Requirements

### Requirement: The fasting slot follows the fasting setting

The footer SHALL show the fasting slot only while fasting is enabled. With fasting disabled the bar SHALL
show the remaining four slots in their existing order, at the same glyph size, and the fasting page SHALL be
unreachable — no slot, no route, no gesture.

Enabling fasting again SHALL restore the slot without a restart.

#### Scenario: fasting turned off

- **WHEN** fasting is disabled in settings
- **THEN** the footer draws four slots — home, diary, quick add, settings — in that order
- **AND** no control anywhere opens the fasting page
- **AND** the remaining glyphs keep their size and the bar keeps its height

#### Scenario: fasting turned back on

- **WHEN** fasting is enabled in settings
- **THEN** the fasting slot returns in third position, between quick add and settings
- **AND** the fasting page opens from it as before
