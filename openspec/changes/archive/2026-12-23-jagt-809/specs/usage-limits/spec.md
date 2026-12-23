## ADDED Requirements

### Requirement: A task has a spend ceiling
`orchestrator.usageLimits.perTask` SHALL hold `tokens`, `costUsd` and `wallClock`, each unset by default, an unset one never reached.
The `budget` job SHALL stop a task past one as `BUDGET`, its evidence naming what is spent and the limit.
Spent is the task's tokens and cost, its agent's sessions and jagt's own reads together; wall clock runs from its first recorded step.
The ceiling holds whatever `usageLimits.enabled` says.
#### Scenario: Tokens past the limit
- **WHEN** ABC-42 has spent 1200000 tokens and `perTask.tokens` is 1000000
- **THEN** it stops as `BUDGET` with evidence `tokens: 1200000 spent, limit 1000000`
#### Scenario: Cost past the limit
- **WHEN** ABC-42 has spent 5.10 USD and `perTask.costUsd` is 5
- **THEN** it stops as `BUDGET` with evidence `cost: 5.10 USD spent, limit 5.00 USD`
#### Scenario: Wall clock past the limit
- **WHEN** ABC-42's first step was 190 minutes ago and `perTask.wallClock` is 3h
- **THEN** it stops as `BUDGET` with evidence `wall clock: 190 min spent, limit 180 min`
#### Scenario: Under every limit, or no limit set
- **WHEN** ABC-42 has spent less than each limit set, or `perTask` is unset
- **THEN** nothing stops it
#### Scenario: Two limits past
- **WHEN** ABC-42 has passed `tokens` and `costUsd` together **THEN** the evidence names both
#### Scenario: A finished task
- **WHEN** ABC-43 is `DEPLOYED`, `REVERTED` or `DONE` and has passed a limit **THEN** nothing stops it
#### Scenario: A lift under the same limit
- **WHEN** the human lifts a `BUDGET` stop and the limit is still passed
- **THEN** the task stops again on the next run of the job; the human raises the limit and restarts jagt first
#### Scenario: Subscription reads off
- **WHEN** `usageLimits.enabled` is false and a limit is passed **THEN** the task stops as `BUDGET`
