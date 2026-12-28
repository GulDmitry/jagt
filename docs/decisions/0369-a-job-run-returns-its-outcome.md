# 0369 — A job run returns its outcome

[← decisions](README.md) · spec: [`unattended-work`](../../openspec/specs/unattended-work/spec.md) · on
[0356](0356-the-job-runner-owns-the-catch-of-every-job.md), [0263](0263-a-job-reports-a-failure-it-handled-through-jobfaults.md),
[0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-26, finishing register row P16 (0356).

## Context

- 0356 left the runner as the one catch, but a job still logged ERROR itself or booked a handled failure through `JobFaults.faulted`.
- The runner could not tell a run that did its work from one that read a failure, found its subject gone or had nothing to do.
- 0356 rejected an outcome type for fear of a second channel beside the exception; the booking beside it was the second channel.

## Decision

- **`BackgroundJob.run` returns a `JobOutcome`**: `Ran`, `Faulted(cause)`, `Gone(what)` or `Skipped(why)`;
  a failure no run can go on from is still a thrown typed failure.
- **`JobExecution` alone logs and counts**: `Faulted` is WARN once per distinct cause and DEBUG after, `Gone` INFO `job dropped`, `Skipped` DEBUG
  `job skipped`; a thrown failure is ERROR as before. A `null` outcome is a `Faulted`.
- **A job books nothing**: it builds no ERROR line and no `faulted` booking; the runner books a `Faulted` until the next run that returns `Ran`.
- **One gate** (0285): row `job-run-returns-outcome` (`JobRunOutcomeFitness`) counts, in a `BackgroundJob`, a `run` that returns `void`,
  a catch with no `throw`, an own ERROR line and an own `faulted(` booking, max 0; it replaces `job-run-no-catch`.
- **`job-catches-report` stays** while the helpers under `job/` still book through `JobFaults.faulted`;
  [0372](0372-an-async-item-is-carried-and-faulted-is-dropped.md) retires it.

## Rejected

- A job returning its outcome with the exception kept for every failure: the runner would still learn a handled failure from a booking.
- A `Gone` built from `TaskMovedOn` inside each job: the runner keeps that mapping.

## Reopens when

- A run needs a fifth outcome the runner must log at a level none of the four has.
