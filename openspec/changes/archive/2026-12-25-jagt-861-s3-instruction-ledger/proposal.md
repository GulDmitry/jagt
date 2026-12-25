## Why

`task_context.md` was both what a session reads and the only record of what it was told, so a relay read the file, appended below it and wrote it back.
A second writer, or a read before a write landed, lost an addition or took a taken one for pending.

## What Changes

- A task holds its instructions as a ledger: each has a placement and a delivery (`Written`, `Read`, `Taken`, `Superseded`).
- `InstructionWriter` alone writes `task_context.md`, rendered from the ledger and never read back.
- A task opened before the ledger has its file imported once, as its first standing instruction.
- A turn that closes marks what the session read as taken; an addition made meanwhile stays owed.
- The relay classes move to `service/relay` and `service/round`; rows `context-file-single-writer`, `context-file-read-back` and `service-root-classes` guard it (0363).

## Capabilities

### New Capabilities

- `instruction-ledger`: a task's instructions are one ledger the context file is rendered from; `runtime` held 215 lines with it, so it is a page of its own (0358).
