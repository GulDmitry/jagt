## Why

A session whose check died on a stopped service of its own setup called it an environment error, left the check unrun and started an unmanaged container.

## What Changes

- The session's standing rules make a stopped service of the worktree's own setup the session's to bring back, then rerun the check.

## Capabilities

### New Capabilities

### Modified Capabilities

- `session-brief`: a check failing on the worktree's own setup is fixed before it is called unrun.
