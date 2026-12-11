# home specification (delta, food-detail-unified)

## ADDED Requirements

### Requirement: The macro bar clears the last macro row

The stacked macro share bar SHALL sit at least one and a half grid units below the last macro row, so
the bar does not crowd the row above it. Nothing else on home SHALL move: the rows above keep their
positions, and the content below the bar keeps its spacing from the bar.

#### Scenario: reading home

- **WHEN** home is drawn
- **THEN** the gap between the last macro row and the stacked bar is at least one and a half grid units
- **AND** the three macro rows keep their current spacing and y positions
- **AND** what follows the bar keeps its current spacing from it
