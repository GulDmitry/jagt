# 0309 — Task state has one writer, and a data file one store

[← decisions](README.md) · rule: [`task-flow`](../../openspec/specs/task-flow/spec.md) ·
on [0144](0144-what-was-told-once-is-one-ledger-written-by-the-reducer.md), [0285](0285-a-guarantee-has-one-gate.md),
[0303](0303-every-applied-move-is-journalled-to-records-moves-jsonl.md)

## Status

Accepted 2026-12-23. Proposal 2 of the whole-project review (JAGT-850).

## Context

- 693 of 2957 commits are fixes, with no downward trend; 130 of 185 recent fixes re-fix a file fixed in the prior 14 days.
- The chart, written by the reducer alone, has had no fix since 2026-12-10.
- Read 2026-12-23: 68 writes of a task go through `TaskStore.reduce`, 21 through `updateTask` in 15 classes
  (marks, refusals, usage, probes, poll stamps, fresh starts, the base branch).
- A raw write passes no chart edge, no move class (0264), no generation check (0261) and no journal line (0303).
- 27 writes of a data file in 23 `usecase` classes call `Files.write*` directly; 11 go through `AtomicFiles`.

## Decision

- **Every change of a stored task is a `TaskMove` the reducer applies**, reached through `TaskStore.reduce` alone.
  - Each raw write becomes a move with its class in every state; a bookkeeping move concerns no region.
  - `updateTask` then leaves `TaskStore`; `StateService` keeps one private write behind `reduce`.
  - `putTask` stays the birth of a task and `removeTask` its end, each with one caller.
- **A data file is written by one of two holders**: `AtomicFiles` for a whole file (`write`) or an append (`append`, read then
  replace), `RollingFile` for a rolling record; a file in a worktree by `FileIo`. Its path comes from `port/host/layout`.
- `state.json` keeps its format: a move writes the record the raw write wrote. `records/moves.jsonl` gains the new
  move names; an old line reads as before.
- **Hard check**, three parts:
  - row `task-state-writers`: a scan of `.updateTask(` in main outside `StateService`, a ratchet at 22 falling to 0;
    at 0 the method is deleted from the port, and the compiler holds the class closed.
  - row `data-file-writers`: a scan of `Files.write`, `writeString`, `newBufferedWriter` and `newOutputStream` in
    `usecase` main outside the two holders and `FileIo`, a ratchet at today's count falling to 0.
  - property `replay-equals-state` in the reducer's properties: the journal of any generated run, replayed through
    the reducer from the task's birth, equals the stored task.
- Cost: about 9 move records, 15 classes moved, 23 writers moved; one day in four steps.

## Rejected

- Event sourcing, the task derived from the journal on read: every stored `state.json` migrates, for no class it closes.
- A list of allowed `with*` callers per field in `FlowDoorsFitness`: one list per field, grown by every new field.
- A lock or transaction around `updateTask`: the write stays unjournalled and unclassed.
- A store port for data files: the two holders exist; a port adds an interface with one implementer.

## Reopen when

- A fix lands for a task field written outside a move after `task-state-writers` is 0.
- The model check passes 120 s with the bookkeeping moves in its universe (0260).
