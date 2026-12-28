# 0298 — A stuck task is one no clock, no session and no stop accounts for

[← decisions](README.md) · rule: [`task-stops`](../../openspec/specs/task-stops/spec.md),
[`engineering`](../../openspec/specs/engineering/spec.md) · on [0260](0260-one-reconciler-owns-the-progress-of-every-in-flight-step.md)

## Status

Accepted 2026-12-23.

## Context

- The refresh's behaviour gate reads `stops.jsonl`; a task that waits for nothing leaves no stop, so it is never counted.
- Every status jagt waits at has a progress clock or a ceiling, and every stop names what ends it (AGENTS.md).
- A task past its ceiling with no stop and no session breaks that rule: a defect nothing records today.

## Decision

- **Stuck** is a read of `state.json` and `stuck.jsonl`: all four hold for a task at one read.
  - Its status is not `DONE`, not paused and not stopped.
  - It has stood unchanged past its exit's ceiling (the status's progress clock or ceiling, as `FlowRules` names it).
  - No session of it runs, and no job holds it (no claim, no round untaken within its own ceiling).
  - No stop names its end, and no outside condition does (`INFRA`, `CHECKS` and `DEPLOY_UNREAD` stand for one).
- **A status with no ceiling is stuck as soon as** it has no running session: the missing exit is the finding (`NO_CEILING`).
  - `DEPLOYED` with no deploy in flight is no such status: nobody holds its turn and it waits only for the done verb, so it is never stuck.
- **One writer**: the reconcile job, on its own beat, appends one line per task newly stuck; it reads, and writes nothing else.
- **The record** `{at, task, alias, status, since, ceiling, reason, steps}` in `stuck.jsonl` beside `stops.jsonl`
  (rolled at 1 MB, kept by `lift`):
  - `at`, `since`: UTC instants of the read and of the status change.
  - `ceiling`: the clock or ceiling past which it stands, by name.
  - `reason`: `NO_SESSION`, `NO_CEILING` or `NO_EXIT`, an enum.
  - `steps`: the newest 20 status changes, as in a stop.
- **Once per standing**: a task already on the last line of `stuck.jsonl` for the same `status` and `since` is not written again.
- **A move or a stop ends it**: the next line of that task answers the earlier; no lift verb, no badge, nothing on the board.
- **The refresh's behaviour gate** (`harness/skills/refresh/triage.sh`) runs the simulation of JAGT-398 at high seeds.
  - The simulation takes a seed count (`-PjqwikTries`), 1000 by default in the gate.
  - It requires a property in the package of each seam with three or more fixes, and lists the `LifecycleRowsWorldModel.EXCLUDED` steps.
  - It reads `stuck.jsonl` and `state.json` through this predicate and prints the stuck count.
  - A non-zero count is a finding: its cause becomes a ceiling, a stop or a simulation case, never a filter in the gate.
  - The simulation reaches the same predicate, so a seed ending stuck fails the property tier of the pyramid.

## Rejected

- A stuck mark on the board: the task already has a status; the fix is its exit, not a new badge.
- The gate re-deriving stuck from `state.json` alone: the second copy of the predicate drifts from the writer's.

## Reopen when

- A status gains an exit no ceiling can name (for example a human's choice with no deadline).
- The simulation cannot reach the reconcile job's predicate without a second copy.
