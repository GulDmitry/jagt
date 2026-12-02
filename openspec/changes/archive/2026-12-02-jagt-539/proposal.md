## Why
A session that reported `IN_PROGRESS` with work not yet shipped and then ended its turn was landed on `REVIEWED` from the checks of the earlier pushed head, so its work was never shipped.

## What Changes
- The tick lands no request-derived status while the task's worktree holds work no ship has carried.
