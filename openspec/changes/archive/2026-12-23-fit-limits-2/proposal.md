## Why

Specs name symbols the code no longer holds, and three requirement bodies pass 500 characters.

## What Changes

- `attention` and `cold-prompts` name `Round.requestOpenedAt`, `StandingMoves.relinked` and `Liveness.cold`.
- `session-host` splits the liveness requirement: the screen rule becomes its own requirement.
- `spec-changes` shortens the postmortem requirement; no trailer rule changes.
- `board-workspace` moves each tab's content from the requirement into a scenario.

## Capabilities

### Modified Capabilities

- `attention`, `cold-prompts`, `session-host`, `spec-changes`, `board-workspace`: wording and symbols only.
