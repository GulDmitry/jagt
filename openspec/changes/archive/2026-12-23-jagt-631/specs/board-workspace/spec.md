## ADDED Requirements

### Requirement: A phase's count names the statuses it counts
A phase's hover SHALL list the distinct status words of the rows it counts, paused and stopped tasks included under their phase.
The phase names stay.
#### Scenario: The human hovers a phase
- **WHEN** the human hovers deploy 3 and its rows read `deployed`, `deploy conflict` and `paused`
- **THEN** the hover lists those three status words
