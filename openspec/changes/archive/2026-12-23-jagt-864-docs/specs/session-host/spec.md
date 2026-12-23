## MODIFIED Requirements
### Requirement: A viewer is a herdr client, not a terminal holding its command
Before a task starts or Focus raises the viewer, jagt SHALL read the process table.
It SHALL open the viewer unless a process whose own executable is herdr runs `session attach <session>`.
#### Scenario: The attach client exited and its terminal stays
- **WHEN** only a terminal process carrying `herdr session attach jagt` as an argument runs
- **THEN** jagt opens the viewer again in the same terminal instance
