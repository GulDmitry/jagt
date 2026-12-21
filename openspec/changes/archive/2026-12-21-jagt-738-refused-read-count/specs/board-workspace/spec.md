## ADDED Requirements

### Requirement: A task's refused Master reads are in its title's hover
The card's title hover SHALL read `Master reads refused: N` once the read gate refused a Master call for the task.
It replaces the unseen warning: no mark, colour or legend row, and the card stays as tall.
#### Scenario: Reads were refused
- **WHEN** the read gate refused 3 Master calls for ABC-42; **THEN** its title's hover reads `Master reads refused: 3`
- **WHEN** none was refused; **THEN** the hover has no such line
