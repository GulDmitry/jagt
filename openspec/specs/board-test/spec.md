# board-test Specification

## Purpose
Holds what isolates a board test from live jobs and shared state; read it before adding a board test or a job the board context schedules.

## Requirements

### Requirement: A board test runs no live job
The board context SHALL schedule only the job a test ticks; a test seeds the state a job would write through `StateService`
(`boardtest-no-live-job`, `BoardNoLiveJobTest`).

#### Scenario: A board test schedules a production job
- **WHEN** a boardTest builds a second Spring context or job catalog, or runs a job other than `breakable`, or the board context schedules one
- **THEN** `boardtest-no-live-job` counts the line, or `BoardNoLiveJobTest` fails naming the scheduled job
