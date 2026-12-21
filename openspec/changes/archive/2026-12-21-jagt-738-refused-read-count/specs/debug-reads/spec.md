## ADDED Requirements

### Requirement: A refused call of a read is counted on its task
Each call the read gate refuses SHALL add one to the `read gate` refusal count of the task its read was for.
The count lives and ends with that task; every refusal path of a run's calls counts.
#### Scenario: Calls outside the worktrees are refused
- **WHEN** the Master reading for ABC-42 is refused two calls; **THEN** ABC-42's `read gate` refusals are 2, whatever the read answered
