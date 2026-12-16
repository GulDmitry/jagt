## MODIFIED Requirements

### Requirement: A session spends few turns
The `context` rules SHALL tell a session that each call re-sends its whole context: independent reads go in one call, each a line range.
A build or lint SHALL run quiet or have its summary read in the run's own call, and every failure it names fixed before the next run.
The `context` rules SHALL tell a session never to read its always-loaded rule file again.
#### Scenario: A build goes red
- **WHEN** ABC-42's build fails on three tests **THEN** the session reads their summary in that call and fixes all three before it reruns
#### Scenario: A lint runs
- **WHEN** ABC-42's session runs a lint **THEN** it runs it quiet and reads its summary, never the whole log
#### Scenario: A rule it needs is already loaded
- **WHEN** ABC-42's session needs a rule from its always-loaded rule file **THEN** it does not read that file again
