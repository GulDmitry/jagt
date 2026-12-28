# 0329 — A working session starts only while the memory fits one more

[← decisions](README.md) · rule: [`AGENTS.md`](../../AGENTS.md) "The human in the loop" · on [0285](0285-a-guarantee-has-one-gate.md)
· spec: [`server-environment`](../../openspec/specs/server-environment/spec.md)

## Status

Accepted 2026-12-24.

## Context

- A pod's memory is 2 to 60 GB. One session holds its CLI, a language server (about 2 GB for a compiled language)
  and a build daemon (up to 1.5 GB); above the cgroup limit the kernel kills a process of the container.
- `maxTasks` counts tasks, not memory; the AGENTS.md line "never a queue" kept a start from waiting.
- The per-session size is an estimate from one laptop measurement (2026-12-20) until a container measurement replaces it.

## Decision

- An idle session ends at its turn's end on a server (`agent.endIdleAtTurnEnd`).
- A session due to start waits while the cgroup memory limit less its use is under `sessionMemoryMegabytes`.
  A new task waits as a pending start naming why; an existing one as a fresh-start wait with the reason on its card.
  Reviews and reads are uncapped.
- One gate, `StartGate` in `SessionLaunch`, which every start crosses; a CPU quota throttles and never kills, so it gates nothing.
- A waiting start runs again through `HeldStarts`, a door beside `IntakeStart` and a `BackgroundJob` of its own: the human's saved command, run
  once one more session fits (`TaskOpeningDoorsFitness`), task or no task; a `command/` class cannot be the door, since `command/` and `job/`
  would form a cycle (`rings`). A late run refused or failing keeps its record as an interrupted start naming why.
- The gate counts a start it let pass as one session of memory used for two minutes (an estimate), since the use read lags the start.
- Unset, or with no cgroup limit, nothing waits: a laptop is never held.
- This reverses "never a queue" for starts only; no slots indicator, no `prune` verb.

## Rejected

- A fixed `maxTasks` per pod: it counts tasks, and a task's memory varies by 10x with its language server.
- A gate per start path: a path missed lets a start past the limit ([0285](0285-a-guarantee-has-one-gate.md)).
- The waiting start run from `FreshStartWaitJob`: that job runs per task, so with no task a held start waited for ever.

## Reopen when

- The container measurement shows the estimate off by more than 2x, or a throttled run passes a timeout of jagt's: then a CPU gate joins.
