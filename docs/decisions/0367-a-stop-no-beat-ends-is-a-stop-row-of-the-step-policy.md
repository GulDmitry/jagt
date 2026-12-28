# 0367 — A stop no beat ends is a row of the step policy

[← decisions](README.md) · spec: [`infra-wait`](../../openspec/specs/infra-wait/spec.md) · on
[0260](0260-one-reconciler-owns-the-progress-of-every-in-flight-step.md), [0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-26, finishing register row P2 (0260).

## Context

- `StepPolicy` held the stop of each step in flight and built every `TaskStop`, but a loop guard, the usage limit and eight owed stops named their
  trigger in the class that found them: `LoopBreaker`, `RateLimitEnding`, `CheckerOutcomes`, `FreshStartBudget`, `CaseDoor`, `RefusedReplies`,
  `ReportEffects`, `ProtectedHandBack`, `BudgetEffect`.
- `stop-has-writer-and-end` could list those writers, never hold a trigger to one table.

## Decision

- **A stop no beat ends is a `StepPolicy.StopRow`**, named as its trigger; a rule hands `row.due(evidence)` on and never names the trigger.
- **`LoopBreaker` lives in `flow/`** beside `StepPolicy`: `task/` cannot import `flow/` without a package cycle.
- **One gate** (0285): `stop-has-writer-and-end` fails a class that builds the trigger of a `StopRow` outside it.

## Rejected

- A row per stop in `ProgressStep`: a guard has no beat, deadline or restart.
- Rows holding each rule's evidence wording: the facts are the caller's, the row names the stop.

## Reopens when

- A stop of a `StopRow` needs a beat of its own: it becomes a `ProgressStep` and leaves the enum.
