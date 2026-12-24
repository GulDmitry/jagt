## ADDED Requirements

### Requirement: A start waits for the memory of one more session on a server
`orchestrator.sessionMemoryMegabytes` SHALL be the memory one working session is expected to take; `jagt.server.yml.dist` sets it,
an estimate until measured. A session due to start SHALL wait while the cgroup memory limit less its use is under that size,
its card naming why; reviews and reads still run. Unset, or with no limit, no start waits.
#### Scenario: A start waits for memory
- **WHEN** the limit less the use is under one session's size and a task is due to start, or to start fresh
- **THEN** no session starts, its card or chip says it waits for memory, and its record ends once the memory has room
