# task-writes Specification

## Purpose
Holds how a stored task and a data file are written; read it before adding a write of either.

## Requirements

### Requirement: A stored task changes only by a move the journal replays
Every change of a stored task SHALL be a `TaskMove` the reducer applies through `TaskReducer.reduce`; `updateTask` is `StateService`'s alone.
The moves of `records/moves.jsonl`, applied from the task's birth, SHALL give the stored task.
#### Scenario: A class writes a task directly
- **WHEN** a class in main calls `updateTask` outside `StateService` **THEN** `task-state-writers` fails naming the line
#### Scenario: A task's journal is replayed
- **WHEN** the journal of ABC-42, a mark and a spend count included, is applied through the reducer from the task's birth
- **THEN** the result equals the stored task

### Requirement: A bookkeeping move concerns no region
What jagt keeps on a task about its own work SHALL be a bookkeeping move.
The kinds are a mark, a refusal, usage, spend, a human wait and an unread round.
More are a fresh-start count, an owed stop, a base branch, probes, unverified checks and a poll stamp.
The reducer SHALL apply it as it stands and journal it; it takes no edge and needs no class in a state.
#### Scenario: A bookkeeping move
- **WHEN** a mark is kept on ABC-42 or a session log's spend is counted for it
- **THEN** the reducer applies the move and `moves.jsonl` gains its line; a spend counted twice from the same mark lands once

### Requirement: A data file is written by one of two holders
A usecase class SHALL write a data file by `AtomicFiles` (a whole file or an append) or `RollingFile` (a rolling record).
A record jagt keeps goes through `KeptRecords`, which answers a `Writing` the caller acts on (`record-writes-typed`).
It SHALL write a worktree file by `FileIo`.
Governs: `orchestrator-backend/usecase/src/main/java/dev/jagt/orchestrator/service/log/KeptRecords.java`
#### Scenario: A usecase class writes a file directly
- **WHEN** a usecase class calls `Files.write`, `writeString`, `newBufferedWriter` or `newOutputStream` outside the holders
- **THEN** `data-file-writers` fails naming the line
