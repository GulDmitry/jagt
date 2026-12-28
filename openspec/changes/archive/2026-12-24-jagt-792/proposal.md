## Why

A session works the slices of a multi-repository plan one after another: the task takes the sum of their wall clock,
and the session's context grows with every slice. A pilot on a two-slice task measured two parallel sub-agents at
about 6 minutes wall against 15.3 for one slice alone, slice contexts 94-117K against the parent's 183-204K.

## What Changes

- The `context` rules tell a session to run independent slices in different worktrees as parallel sub-agents,
  each given only its slice and the shared contract, and to integrate their reports.
- A slice under about 10 calls (estimate) stays in the session: a sub-agent's start is not free.

## Capabilities

### Modified Capabilities

- `session-brief`: a session parallelises independent slices.
