# 0301 — A task leaves no container stack running between its checks

[← decisions](README.md) · rule: [`platform`](../../openspec/specs/platform/spec.md) · on [0130](0130-every-third-party-is-a-configured-seam.md),
[0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-22.

## Context

- `WorktreeContainers.stop` ran from `WorktreeRemoval` alone, so a stack lived as long as its worktree.
- Three open tasks each kept a seven-container stack up for days with no check running; the load killed one service for memory.

## Decision

- The seam gains `suspend(worktree)`: the same projects as `stop`, stopped with their volumes kept.
  `stop` stays the removal's `down -v`.
- jagt calls `suspend` at two points, each the one gate its path crosses:
  - the end of a verification (`VerifyJob`), which runs every probe and the project's command;
  - the hand-over of a task to REVIEW_PENDING, CI_POLLING or a stop (`StackHandOver`, one listener on the state write,
    the gate every status change crosses); it raises `start-triggers` to 60.
- No core or service code names a technology; each driver implements `suspend` (`none` does nothing).
- A failure is one WARN naming the cause and the stacks left running; it never stops a move.

## Rejected

- A stop after each probe in `PlanProbing`: every probe already runs under `VerifyJob`, so a second gate stops a stack mid-round.
- A flag on `stop` for keeping volumes: a mode is a named method.

## Reopen when

- A probe runs outside VERIFYING.
