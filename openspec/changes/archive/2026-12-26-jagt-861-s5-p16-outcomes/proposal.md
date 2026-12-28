## Why

A job still logged ERROR or booked a handled failure itself, so the runner could not tell a run that did its work from one that read a failure, found its subject gone or had nothing to do (decision 0369).

## What Changes

- `BackgroundJob.run` returns a `JobOutcome`: `Ran`, `Faulted(cause)`, `Gone(what)` or `Skipped(why)`; `JobExecution` alone logs, picks the level and counts the fault.
- `RunningJarWatch` and `ReviewSignalsJob` stop logging and booking; the first throws a typed `RunningJarRewritten`, the second returns `Faulted`.
- Row `job-run-returns-outcome` replaces `job-run-no-catch`.
