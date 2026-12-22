## Why

A task's container stacks ran for days between its checks: `WorktreeContainers.stop` ran only when the worktree was removed.

## What Changes

- A second seam call, `suspend`, stops a worktree's stacks and keeps their volumes; the driver for each technology implements it.
- jagt calls it when a verification ends, and when a task leaves the session's hands (REVIEW_PENDING, CI_POLLING, a stop).
- The next check or session starts the stacks again.

## Capabilities

### Modified Capabilities

- `platform`: a requirement names the suspend stop points beside "jagt stops a worktree's container stacks".
