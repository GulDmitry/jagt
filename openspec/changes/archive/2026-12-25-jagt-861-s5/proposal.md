## Why

A background job logged, caught or counted its own run, so each job reported a failure its own way and some swallowed it.

## What Changes

- The runner alone catches a job's run: it logs it, counts the fault and keeps the job failed until its next clean run.
- A task that moved on or was removed while a job read it ends the run at INFO as `job dropped`, never ERROR.
- A job that must not end its run on one item's failure isolates the item through `JobFaults.isolated`.
- A catch in a `BackgroundJob` class that does not rethrow fails the fitness `job-run-no-catch`.
- A refine ledger that cannot be kept ends the run with the job's failure instead of one WARN.

## Capabilities

### Modified Capabilities

- `unattended-work`: the runner owns the catch of every job.
- `refine`: an unkept ledger is the job's failure.
