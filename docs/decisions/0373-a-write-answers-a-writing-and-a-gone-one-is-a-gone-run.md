# 0373 — A write answers a `Writing`, and a gone one is a `Gone` run

[← decisions](README.md) · spec: [`unattended-work`](../../openspec/specs/unattended-work/spec.md) · on
[0372](0372-an-async-item-is-carried-and-faulted-is-dropped.md), [0370](0370-a-task-job-returns-its-outcome-and-a-helper-its-failure.md),
[0369](0369-a-job-run-returns-its-outcome.md), [0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-26, fourth slice of register row P16 (0356, 0369, 0370, 0372).

## Context

- `JagtJson.write`, `MasterReview.write`, `ReviewSeal.store` and `MasterDecisions.record` answered a boolean or nothing; a worktree `done` removed
  was told by an INFO line inside the service, and the Master job could not return `Gone`.
- A plan whose worktree vanished counted as unwritten: it was marked, asked once more and left to the human.

## Decision

- **`task/observe/Writing` is the result of a write to a record jagt keeps**: `Written`, `Unwritten(cause)`, `Gone(what)`. It lives beside `Reading`
  in the centre, for the service ring must not import `job.JobOutcome` and no one feature owns it.
- **A service logs nothing for a dropped write**: `JagtJson.gone` answers the `Gone`; the runner alone logs `job dropped` at INFO.
- **`JobOutcome.of(Writing)` maps it**: `Written` is `Ran`, `Unwritten` is `Faulted` with its cause, `Gone` is `Gone` naming the worktree.
  `MasterReviewJob` returns it for the round or plan it asked; `JobOutcome.gone` returns with that first caller.
- **`MasterPanel.plan` marks a plan unwritten only for `Unwritten`**: a `Gone` plan is neither retried nor left to the human.
- **`flow/Writing`, a package-private applier of write effects, becomes `WrittenEffects`**: `duplicate-simple-names` bars two top-level `Writing`s.
- **`MasterDecisions.record` answers a `Writing`** that its callers (a relay already sent) do not map: a decision for a task done removed is moot.

## Rejected

- `JobOutcome` in `service/`: the service ring would import the job ring.
- A `Writing` per feature (`MasterWrite`): the same three answers, named once.

## Reopens when

- A caller of `MasterDecisions.record` must stop on a `Gone` or an `Unwritten` rather than go on.
