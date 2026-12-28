## Why

Four idle task sessions each held a 2 GB language server for days; swap filled the machine. Only `done` reaped a worktree's processes.

## What Changes

- A minute job ends a session idle past the cache lifetime at an idle-by-design status: window closed, worktree processes and descendants reaped.
- A relay to an ended session starts fresh.
- Out of scope: the server policy and the cgroup cap.

## Capabilities

### Modified Capabilities

- `runtime`: "jagt reaps a worktree's processes" rewritten.
