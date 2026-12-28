## Why

The live log of 2026-12-14 showed `master review unwritable` at ERROR with NoSuchFileException: `done` had deleted the worktree, and a Master read of it finished one second later.

## What Changes

- A Master write for a task whose worktree no longer exists writes nothing, never recreates the worktree, and is logged at INFO as gone.
- An unwritable file in an existing worktree stays ERROR.
- Out of scope: any other writer under a worktree.

## Capabilities

### New Capabilities

### Modified Capabilities

- `git`: a new scenario under "Done retires checkouts, never in bulk".
