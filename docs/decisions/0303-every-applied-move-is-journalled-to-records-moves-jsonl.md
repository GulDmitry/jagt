# 0303 — Every applied move is journalled to records/moves.jsonl

[← decisions](README.md) · rule: [`task-flow`](../../openspec/specs/task-flow/spec.md)
· on [0264](0264-a-move-has-a-declared-class-in-every-state.md), [0285](0285-a-guarantee-has-one-gate.md)

## Status

Proposed 2026-12-05, by the owner; accepted by the commit landing the journal.

## Context

- A finished task keeps its statuses only, at most 50 steps (`finished.jsonl`); the moves that led there are gone.
- No real task can be replayed through `TaskReducer`, so a regression a real task met cannot become a test.
- Six writes sat beside the chart (triaged, both told, untold, request holder first, threads read, repo left), so no
  record of moves could be complete.

## Decision

- **`TaskReducer` reports each move it applies** as `flow/AppliedMove` (alias, move, time) through its fourth outlet, beside dropped,
  unclassified and violated.
  - The six writes beside the chart are chart moves now, through the same private `step`; their signatures and callers stay.
  - One outlet is the one gate: a write that is no move reaches the journal by no other path.
- **`service/journal/MoveJournal` appends one JSON line per applied move** to `records/moves.jsonl` through `RecordPaths` and `RollingFile`.
  - A move with no time is stamped from the injected `Clock`; a move of a task with no alias is not kept.
  - A write failure logs `move not recorded` with its `cause`; it never stops the task.
- **A line reads back as the same move**: `TaskMove` carries Jackson simple type names, and each move record is readable by them.
- **The journal is a record, never state**: nothing in jagt reads it back to decide a status.
- **The outlet is a `Consumer` the reducer's wiring (`FlowWiring`) binds to `MoveJournal`**, so the reducer knows no file.

## Consequences

- A real task's trail can be replayed through `TaskReducer` as a regression case (the replay corpus is a later task).
- The file grows with every move; `RollingFile` bounds it as it bounds the other records.
- A new kind of move is journalled with no further code.

## Rejected

- Widening `finished.jsonl`: it holds a status per step, not the move, and only for a finished task.
- A journal write inside `step`: the reducer is a pure table; the write is the outlet's.
- Keeping a move of a task with no alias: it has no key to replay under.
