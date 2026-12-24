## MODIFIED Requirements

### Requirement: A session spends few turns
The `context` rules SHALL tell a session that each call re-sends its context: independent reads go in one call, each a line range or `file#heading`.
A red build's summary SHALL be read in the run's own call and every failure it names fixed before the next run.
Independent slices in different worktrees SHALL each run as a sub-agent given only its slice and the contract.
A slice under about 10 calls SHALL stay in the session.
#### Scenario: A build goes red, or independent slices
- **WHEN** ABC-42's build fails on three tests **THEN** the session reads their summary in that call and fixes all three before it reruns
- **WHEN** ABC-42's plan holds slices in repositories alpha and beta, neither needing the other's result
- **THEN** one sub-agent per slice works in its worktree, given its slice and the shared contract, and the session integrates their reports
- **WHEN** the beta slice is a one-line change **THEN** the session makes it itself; **WHEN** it needs alpha's result **THEN** they run in order
