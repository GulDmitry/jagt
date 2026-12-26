# 0356 — The job runner owns the catch of every job

[← decisions](README.md) · rule: [`unattended-work`](../../openspec/specs/unattended-work/spec.md) ·
on [0263](0263-a-job-reports-a-failure-it-handled-through-jobfaults.md), [0250](0250-a-catch-names-its-failure-and-reports-it.md),
[0285](0285-a-guarantee-has-one-gate.md)

## Status

Proposed 2026-12-25 for register row P16, awaiting the owner's acceptance.

## Context

- A `BackgroundJob` caught, logged or counted its own run, so each job reported a failure its own way and some swallowed it.
- 17 fixes of 2026-11-26 to 2026-12-22 were this one breach: an ERROR for an expected race after `done`, a failure a job handled and
  nobody counted, a trigger that threw, a repeat cause logged on every run.
- `job-catches-report` held only that a catch books `faulted(`; it let a job keep its catch, its log line and its swallowed failure.

## Decision

- **The runner alone catches a job's run**: `JobExecution` logs it, `JobFailures` picks the level and counts the repeats, and the job
  stays failed until its next clean run. A job body throws a typed failure and never catches to report.
- **An expected absence is the runner's too**: `TaskMovedOn` ends the run at INFO as `job dropped`, never ERROR; the next run reads the task as it is.
- **An item that must not end the run** goes through `JobFaults.isolated(subject, effect, work)`: logged WARN, booked, the next item runs.
- **A read or write a job needs sits in the collaborator owning that file or endpoint**, which names its failure (`AliveFile`, `JarStamps`,
  `ServedModels`, `ProjectCloner`, `HuskSweep`, `HeldStartResume`).
- **Row `job-run-no-catch`** counted a catch with no `throw`, max 0;
  [0369](0369-a-job-run-returns-its-outcome.md) replaces it with `job-run-returns-outcome`.
- **Row `job-catches-report` stays** until [0372](0372-an-async-item-is-carried-and-faulted-is-dropped.md) retires it.

## Rejected

- A job returning `Ran`, `Faulted` or `Gone`: taken later by [0369](0369-a-job-run-returns-its-outcome.md),
  once the booking beside the exception proved the second channel.
- One `catch` per job class with a fitness allow-list: the breach returns with the next job.

## Reopen when

- A job needs a failure the runner cannot tell from a defect, such as a typed one that is neither a refusal nor an absence.
