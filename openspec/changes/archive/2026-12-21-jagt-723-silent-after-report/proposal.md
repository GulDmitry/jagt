## Why

A session silent after its own report was never nudged: its first `watchdog.staleAfter` was spent on a retry that did nothing, and the human was told at once.
One chain wakes a silent session, so a session ending its turn silent, after a report or not, takes it.

## What Changes

- A session at an agent-owned status that ended its turn silent, after its own report or not, goes through the cold-prompts chain.
- A nudged session that resumes and ends its turn silent again takes the chain afresh.
- The human is told where that chain ends, or where a wake fails.

## Capabilities

### Modified Capabilities

- `attention`: a session silent after its own report is the human's only where the cold-prompts chain ends.
- `cold-prompts`: the chain covers a turn ended after the session's own report and a nudged session silent again.
