## MODIFIED Requirements

### Requirement: A start waits for the memory of one more session on a server
`orchestrator.sessionMemoryMegabytes` SHALL be the memory one working session is expected to take; `jagt.server.yml.dist` sets it,
an estimate until measured. A session due to start SHALL wait while the cgroup memory limit less its use, inactive page cache left out,
is under that size; unset, or with no limit, no start waits.
A start held for memory SHALL run from its own job once one more session fits, task or none.

#### Scenario: A start waits for memory
- **WHEN** the limit less the use is under one session's size and a task is due to start, or to start fresh
- **THEN** no session starts, and its card or chip says it waits for memory
- **AND** its record ends once the memory has room; reviews and reads still run
- **WHEN** the limit fits one session and two starts come in one tick **THEN** the second waits
- **WHEN** a start passes the gate **THEN** it counts as one session of memory used for two minutes, an estimate of its settling
- **WHEN** the use read holds 256 MB of inactive page cache **THEN** the use is 256 MB lower
- **WHEN** jagt restarts while ABC-42's fresh start waits for memory
- **THEN** its first read starts the session, or waits again with the card saying so
