# 0363 — A task's context file is rendered from its instruction ledger by one writer

[← decisions](README.md) · rule: [`AGENTS.md`](../../AGENTS.md) "First priority" · on
[0285](0285-a-guarantee-has-one-gate.md), [0311](0311-a-code-review-request-is-one-ledger-with-one-writer.md),
[0237](0237-a-test-waits-on-state.md)

## Status

Proposed 2026-12-25 for register row S3, awaiting the owner's acceptance.

## Context

- `task_context.md` was both the instruction a session reads and the only record of what it was told: a relay read the file,
  appended below it and wrote it back, under a lock held per task.
- A reader of the file learned what the session still owed by parsing its text; a second writer, or a read before a write
  landed, lost an addition or took a taken one for pending.
- One relay class held the round, the carried block and the file, beside the other classes of `service/`.

## Decision

- **The task's `instructions` are the one source**: a typed `Instruction` (`seq`, `text`, `STANDING` or `ADDED`) with a `Delivery`
  (`Written`, `Read`, `Taken`, `Superseded`), each naming the states it can pass to. A standing instruction replaces what stood, an
  addition stands beside it until taken; at most twenty replaced ones stay, without text.
- **The moves go through the reducer** (`InstructionMoves`): an addition is `Written`, telling the session marks it `Read`, and
  `TurnClosed` marks `Read` as `Taken`, leaving `Written` alone.
- **`InstructionWriter` alone writes the file**, rendered from the ledger, never read back (`context-file-single-writer`,
  `context-file-read-back`). `ContextMigration` reads the file of a task opened before the ledger once, as its first standing
  instruction; `NotesDue`, `TaskNotes` and the stand read its stamp or its text for their own reason.
- **`service/relay` and `service/round` own the relay and the round**; the root of `service/` only falls (`service-root-classes`).
- **The ledger requirement is the capability `instruction-ledger`**: `runtime` passes 200 lines with it
  ([0358](0358-a-spec-over-its-page-budget-splits-by-topic.md)); `spec-capabilities` rises 67 to 68.
- **`FreshStarts.freshWaits` stays in memory**: a restart re-delivers through `Turn.START_WAITS`, which the ledger does not replace.

## Rejected

- A lock around read, append and write of the file: it holds for one process and for none of the readers.
- A threaded race test: 0237 forbids threads in a test; serialised additions from a stale snapshot and the exhaustive
  interleaving in `InstructionsProperties` pin the same guarantee.
- A ledger of text only: what the session took is a fact the reconcile tick reads, and a flag per string drifts.

## Reopen when

- A second kind of file is rendered from the ledger, or a reader needs the text the file holds beyond the ledger.
- A restart loses a fresh start that waited, which the in-memory wait cannot rule out.
