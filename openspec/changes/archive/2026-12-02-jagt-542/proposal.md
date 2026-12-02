## Why
A probe running `docker compose` read the `PWD` jagt started in, so a compose file mounting `${PWD}` mounted jagt's own directory instead of the task's worktree.

## What Changes
- A probe runs with `PWD` set to its worktree, as a shell's `cd` sets it.

## Impact
- `ProcessRunner`
