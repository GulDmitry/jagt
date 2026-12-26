## MODIFIED Requirements

### Requirement: Unattended work is a declared kind
Each unattended job SHALL be a `job/Job`: id, one line for the human, an interval or `null` for once at startup, `run()` returning its outcome.
`job/Jobs` schedules each on the shared `TaskScheduler` once ready: never overlapping itself, the next run stamped from the start of the last,
a throw booked against that job. A job failing with one cause run after run logs ERROR once, DEBUG after, and ERROR with `repeats` at most hourly.
#### Scenario: Anything else running
- **WHEN** you ask what else runs behind your back **THEN** the header shows the next unattended job and one that failed; `jobs` has the detail
#### Scenario: A job names itself nothing, or outlasts its interval
- **WHEN** a job declares a blank id
- **THEN** jagt refuses to start, naming the job's class
- **AND** a run lasting longer than the job's interval is followed the moment it ends, never beside it
#### Scenario: A job fails every minute
- **WHEN** a job fails alike every tick for an hour **THEN** the log holds the first ERROR and a repeat ERROR with the runs since
#### Scenario: A job handles a failure itself
- **WHEN** a job reads a failed answer and returns `Faulted`, or isolates one item's failure through `JobFaults.isolated`, and the run goes on
- **THEN** the head's jobs chip and `jobs` name that job with its first cause until a run returns `Ran`; the runner logs it WARN once, DEBUG on repeat
- **WHEN** a job has nothing to start and returns `Skipped` **THEN** the runner logs DEBUG only and the job shows clean
- **WHEN** a run returns no outcome **THEN** the runner counts it `Faulted`, cause `the run returned no outcome`
- **WHEN** a job that runs per task meets a failure on some of its tasks **THEN** its run answers the first such `Faulted`, else the first `Gone`
- **WHEN** a helper meets a failure **THEN** it returns the cause and books nothing; the job returns it as `Faulted`
- **WHEN** an item runs on another thread through `JobFaults.carry` and fails with a `PortFailure`
- **THEN** it is logged WARN and booked against the run that carried it, even after that run ended
#### Scenario: A task moved on while a job read it
- **WHEN** a job meets a task removed or moved on since it read it, and returns `Gone` or throws `TaskMovedOn`
- **THEN** the run ends with one INFO line `job dropped`, no ERROR, no failure; the next run reads the task as it is
#### Scenario: A job cannot write its own file
- **WHEN** a job's stamp file cannot be written
- **THEN** the run fails with that cause, once ERROR by the runner, and the job shows failed until a run writes it
