## MODIFIED Requirements

### Requirement: Unattended work is a declared kind
Each unattended job SHALL be a `job/Job`: id, one line for the human, an interval or `null` for once at startup, `run()` returning its outcome.
`job/Jobs` schedules each on the shared `TaskScheduler` once ready: never overlapping itself, the next run stamped from the start of the last,
a throw booked against that job. A job failing with one cause run after run logs ERROR once, DEBUG after, and ERROR with `repeats` at most hourly.
#### Scenario: Anything else running
- **WHEN** you ask what else runs behind your back **THEN** the header shows the next unattended job and one that failed; `jobs` has the detail
#### Scenario: A job names itself nothing, or outlasts its interval
- **WHEN** a job declares a blank id **THEN** jagt refuses to start, naming the job's class
- **AND** a run lasting longer than the job's interval is followed the moment it ends, never beside it
#### Scenario: A job fails every minute
- **WHEN** a job fails alike every tick for an hour **THEN** the log holds the first ERROR and a repeat ERROR with the runs since
#### Scenario: A job handles a failure itself
- **WHEN** a job returns `Faulted` for a failure it read, a helper returned or a write met, or isolates an item's through `isolated` or `carry`
- **THEN** the head's jobs chip and `jobs` name that job with its first cause until a run returns `Ran`; the runner logs it WARN once, DEBUG on repeat
- **WHEN** a job returns `Skipped` or `Ran` **THEN** the runner logs DEBUG only (`job skipped`, `job ran`), so every outcome ends in a runner line, and the job shows clean
- **WHEN** a run returns no outcome **THEN** the runner counts it `Faulted`, cause `the run returned no outcome`
- **WHEN** a task job faults, or a Master write answers `Unwritten` or `Gone` **THEN** its run answers the first fault, else the first `Gone`
#### Scenario: A task moved on while a job read it
- **WHEN** a job meets a task or its worktree removed or moved on since it read it, and returns `Gone` or throws `TaskMovedOn`
- **THEN** the run ends with one INFO line `job dropped`, no ERROR, no failure; the next run reads the task as it is
#### Scenario: A job cannot write its own file
- **WHEN** a job's stamp file cannot be written
- **THEN** the run fails with that cause, once ERROR by the runner, and the job shows failed until a run writes it
