# 0275 — A running task refreshes its local files by a verb

[← decisions](README.md) · rule: [`task-start`](../../openspec/specs/task-start/spec.md) · on [0176](0176-every-kind-has-a-ceiling.md)

## Status

Accepted 2026-12-02.

## Context

- `worktree.copyGlobs` files reach a worktree once, at the cut; a base file changed later stayed stale until the task was redone.
- The copy is `WorktreeSetup`'s; a second copy of it would drift from it.

## Decision

- **`refresh` is a session-group `TaskAction`, its MCP tool `refresh_files`**: the cut's copy runs again, a tracked file left alone.
- **It ends finished or failed with its cause**: the card and the tool answer the same sentence.
- **Two ceilings rise by one** (`fitness.yml`, 0176): `capabilities` 18 to 19 (one verb, one capability) and `public-surface` 87 to 88 (the tool).
- **What it replaces**: the delete and re-cut of a task to get a changed `.env`.

## Rejected

- A flag on `respawn`: a restart of the session is not a copy of files.
- A copy of the walk beside `WorktreeFiles.copyLocalFiles`: both now share one walk.

## Reopen when

- A project's files must follow the base without a press: a watcher would replace the verb.
