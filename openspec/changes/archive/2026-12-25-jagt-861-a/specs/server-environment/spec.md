## MODIFIED Requirements

### Requirement: A start waits for the memory of one more session on a server
`orchestrator.sessionMemoryMegabytes` SHALL be the memory one working session is expected to take; `jagt.server.yml.dist` sets it,
an estimate until measured. A session due to start SHALL wait while the cgroup memory limit less its use is under that size,
its card naming why; reviews and reads still run. Unset, or with no limit, no start waits.
The use SHALL leave out inactive page cache. A start the gate let pass SHALL count as one session of memory used for two minutes, an estimate of its settling.
A start held for memory SHALL run from its own job once one more session fits, whether or not any task exists. A session whose memory wait a restart cut SHALL start on its task's first read.
#### Scenario: A start waits for memory
- **WHEN** the limit less the use is under one session's size and a task is due to start, or to start fresh
- **THEN** no session starts, its card or chip says it waits for memory, and its record ends once the memory has room
- **WHEN** the limit fits one session and two starts come in one tick **THEN** the second waits
- **WHEN** the use read holds 256 MB of inactive page cache **THEN** the use is 256 MB lower
- **WHEN** jagt restarts while ABC-42's fresh start waits for memory **THEN** its first read starts the session, or waits again with the card saying so
