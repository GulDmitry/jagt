# 0370 — A task job returns its outcome and a helper its failure

[← decisions](README.md) · spec: [`unattended-work`](../../openspec/specs/unattended-work/spec.md) · on
[0369](0369-a-job-run-returns-its-outcome.md), [0263](0263-a-job-reports-a-failure-it-handled-through-jobfaults.md),
[0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-26, second slice of register row P16 (0356, 0369).

## Context

- 0369 made `BackgroundJob.run` return a `JobOutcome`, yet a helper under `job/` still booked its failure through `JobFaults.faulted`.
- A `TaskJob.run` returned `void`, so no task job could return the failure its helper met.

## Decision

- **`TaskJob.run` returns a `JobOutcome`**; `runOn` answers the first `Faulted` of the tasks it ran, else the first `Gone`, else `Ran`.
- **A helper returns its failure and books nothing**: the owning job returns it as `Faulted`; the helper logs no WARN of its own,
  for the runner logs the cause once.
- **A read answering nothing with a failure is `JobOutcome.of(answer)`**: one mapping for every job.
- **A catch returning `JobOutcome.faulted` is not silent** for `silent-catches` (0250): the failure leaves the catch as a value.
- **`JobFaults.faulted` stays** until the helpers still booking through it return theirs;
  [0372](0372-an-async-item-is-carried-and-faulted-is-dropped.md) drops it.
- **`JobOutcome.gone` returns** with its first caller, never before (`members-called-from-main`).

## Rejected

- A second `run` on `TaskJob` for the jobs that fault: two entry points for one job.
- A thrown typed failure per task: it would end the run for the other tasks.

## Reopens when

- A task job needs an outcome per task the runner must log apart, not one for the run.
