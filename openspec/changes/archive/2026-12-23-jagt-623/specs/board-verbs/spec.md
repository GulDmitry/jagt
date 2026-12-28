## ADDED Requirements

### Requirement: A stop says its cause once and what lifting it does
A stopped card SHALL name its cause once, on its stop badge; its title stays the task's own and its hint repeats no cause.
`Lift stop` SHALL say in its hover what the task does next.
#### Scenario: A card stopped on SHIPS
- **WHEN** ABC-42 is stopped on SHIPS
- **THEN** its badge reads `lift the stop — ships with no new note` and neither its title nor its hint repeats that reason
- **AND** hovering `Lift stop` says that auto-review and the arbiter may move the task again
