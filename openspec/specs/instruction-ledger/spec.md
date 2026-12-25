# instruction-ledger Specification

## Purpose
Holds how a task keeps the instructions its session owes and renders `task_context.md`; read it before changing a relay or that file.

## Requirements

### Requirement: A task's instructions are one ledger the context file is rendered from
A task SHALL hold its session's instructions oldest first, each `Written`, `Read`, `Taken` or `Superseded`.
`InstructionWriter` SHALL be the only writer of `task_context.md`: it renders the file from the ledger and never reads it back
([0363](../../../docs/decisions/0363-a-task-context-file-is-rendered-from-the-instruction-ledger-by-one-writer.md)).
#### Scenario: An addition stands under the brief
- **WHEN** ABC-42 holds the brief "Build the export." and an addition "Keep both imports." is relayed
- **THEN** `task_context.md` holds the brief, a line `--- added by jagt; the instruction above still stands ---`, then the addition
#### Scenario: A task opened before the ledger is imported once
- **WHEN** ABC-42 has an empty ledger and a `task_context.md` reading "Resolve the conflict.", and an addition is relayed
- **THEN** the file's text becomes its first standing instruction, the addition stands beneath it, and a later edit of the file is never read
#### Scenario: A session takes what it was told to read
- **WHEN** the session is told to read what is written **THEN** each instruction written stands `Read`
- **WHEN** the session's turn closes **THEN** each instruction read stands `Taken`
#### Scenario: An addition made meanwhile stays owed
- **WHEN** an addition is written after the session was told, and the turn closes
- **THEN** the earlier instruction is `Taken` and the addition stays `Written`
#### Scenario: A standing instruction keeps what is still owed
- **WHEN** a standing instruction is given while an addition the session never took stands
- **THEN** the addition stays in the file beside the new instruction; a taken one is replaced
