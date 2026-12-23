## MODIFIED Requirements
### Requirement: A session spends few turns
The `context` rules SHALL tell a session that each call re-sends its whole context: independent reads go in one call, each a line range; a section a lookup names as `file#heading` is read by its heading.
A red build's summary SHALL be read in the run's own call and every failure it names fixed before the next run.
#### Scenario: A build goes red
- **WHEN** ABC-42's build fails on three tests **THEN** the session reads their summary in that call and fixes all three before it reruns
