## Why

A repository's `setupCommand` and `installCommand` can create state outside the worktree that nothing removes with it, and jagt knows nothing of what its owner's commands create.

## What Changes

- A repository names `teardownCommand`, run in a task's worktree before jagt removes it; a failure or the limit logs one WARN and the removal goes on.
- The command runs at the one gate every removal of a task's worktree crosses (`WorktreeDisposal.removeWorktree`).
- A session stops and removes what it started itself before it hands back.
- Six scenarios of `task-start` merge in pairs, so the page stays inside its line budget.
