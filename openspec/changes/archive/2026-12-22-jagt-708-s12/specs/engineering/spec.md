## MODIFIED Requirements

### Requirement: A task's wait is reported by reason
`waitReport --task=<id or alias>` SHALL print the task's wall clock, agent active time and human wait by reason, and write nothing.
#### Scenario: A task has waits and session logs
- **WHEN** `waitReport` runs on a task whose record holds waits **THEN** it prints each reason with its count and hours; a wait still open ends now
- **AND** agent active time counts model gaps up to 5 min, tool calls up to 30 min once (shell calls apart), naming each missing log
- **AND** it leaves the `downtimes` stretches out of each wait, and prints them with the restarts and fresh starts; unaccounted is the wall clock less all of these
