## ADDED Requirements

### Requirement: Fresh starts for the context limit are bounded
A task SHALL start at most `orchestrator.agent.freshStartCap` (default `10`; below `1` the default) sessions fresh for the context limit.
Past the cap no fresh session starts, the instructions stay written, and the task stops as `FRESH_STARTS`, its evidence naming the count.
The count starts again from zero once that stop is set.
A relay SHALL start no fresh session for the context limit less than a minute after the task's previous one, whatever the check says.
#### Scenario: A task past the cap
- **WHEN** ABC-42's sessions were started fresh for the context limit ten times, the cap is `10`, and an eleventh relay is due
- **THEN** no session starts, and the task stops, the card asking to lift the stop with the count `10` named
#### Scenario: A relay right after a fresh start
- **WHEN** a relay for the context limit finds ABC-42's session started fresh thirty seconds ago
- **THEN** no second fresh session starts, and the count stays as it was
#### Scenario: Other causes are not counted
- **WHEN** ABC-42's session starts fresh because its cache expired
- **THEN** the count for the context limit does not change
