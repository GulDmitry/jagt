## MODIFIED Requirements

### Requirement: Unattended work is a declared kind
Each unattended job SHALL be a `job/Job`: id, one line for the human, an interval or `null` for once at startup, `run()`. `job/Jobs` schedules each on
the shared `TaskScheduler` once ready: never overlapping itself, the next run stamped from the start of the last, a throw booked against that job.
A job SHALL hold no catch of its own but one rethrowing a typed failure (`job-run-no-catch`): the runner logs the failure, counts it and keeps the job
failed until its next clean run. A job failing with one cause run after run logs ERROR once, DEBUG after, and ERROR with `repeats` at most hourly.
#### Scenario: Anything else running
- **WHEN** you ask whether anything else runs behind your back
- **THEN** the header shows the next unattended job, and one that failed; `jobs` has the detail
#### Scenario: A job names itself nothing, or outlasts its interval
- **WHEN** a job declares a blank id
- **THEN** jagt refuses to start, naming the job's class
- **AND** a run lasting longer than the job's interval is followed the moment it ends, never beside it
#### Scenario: A job fails every minute
- **WHEN** a job fails with the same cause on every tick for over an hour
- **THEN** the log holds its first ERROR and a repeat ERROR carrying the runs since
#### Scenario: A job handles a failure itself
- **WHEN** a job reads a failed answer, or isolates one item's failure through `JobFaults.isolated`, and the run goes on
- **THEN** the head's jobs chip and `jobs` name that job with its run's first cause, until its next run begins
#### Scenario: A task moved on while a job read it
- **WHEN** a job's run meets a task that was removed or changed status since the job read it
- **THEN** the run ends with one INFO line `job dropped`, no ERROR and no failure on the job; the next run reads the task as it is
#### Scenario: A job cannot write its own file
- **WHEN** a job's stamp file cannot be written
- **THEN** the run fails with that cause, once ERROR by the runner, and the job shows failed until a run writes it
