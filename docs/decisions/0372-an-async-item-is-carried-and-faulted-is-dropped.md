# 0372 — An async item is carried, and `JobFaults.faulted` is dropped

[← decisions](README.md) · spec: [`unattended-work`](../../openspec/specs/unattended-work/spec.md) · on
[0370](0370-a-task-job-returns-its-outcome-and-a-helper-its-failure.md), [0369](0369-a-job-run-returns-its-outcome.md),
[0356](0356-the-job-runner-owns-the-catch-of-every-job.md), [0263](0263-a-job-reports-a-failure-it-handled-through-jobfaults.md),
[0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-26, third slice of register row P16 (0356, 0369, 0370).

## Context

- Five helpers still booked their failure through `JobFaults.faulted`, so the job could not return it.
- An item run on another thread had to book its own failure, with its own catch.

## Decision

- **A helper returns its failure** (`Optional<String>`, a result record or a `Judgement`); the job returns `Faulted` from it.
  A helper that knows a subject the runner cannot (a role, a branch, a request) keeps one WARN with it.
- **`JobFaults.carry(subject, effect, work)` isolates**: it catches a `PortFailure`, logs WARN `job item failed` and books the cause
  against the run that carried it, on whatever thread it runs.
- **`JobFaults.faulted` is dropped** with `FakeJobFaults.faulted`; `isolated`, `reported` and `carry` stay.
- **Code review returns what it read**: `ReviewReads.unread` and `outcomeOf` map a failed read to `Faulted`; `PreShipReview`, `CodeReviewJob`
  and `BotAnswerJob` answer the first fault of their reads.
- **A red whose deploy worktree did not open is a `Faulted` read** (`DeployPipelines.Kind.UNOPENED`).
- **`ProjectClonesJob.cloneAtStart` holds no job port**: at start the runner has no run to book against, so a `PortFailure` is logged WARN.
- **Row `job-catches-report` retires** with `JobCatchFitness`; `job-run-returns-outcome` (0369) is the one gate of a job's catch.

## Rejected

- `carry` that only books: the item's own catch stays, and the log line differs per site.
- Keeping `faulted` for a thread nothing carried: its failure would book against no run.

## Reopens when

- An async item needs a failure the run must stop on, not book.
