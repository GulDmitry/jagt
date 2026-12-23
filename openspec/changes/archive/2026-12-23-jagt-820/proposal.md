## Why

A same-day fix must branch from the production line, not the integration base; a task was always cut from the project's base.

## What Changes

- `projects.<p>.baseByMarker`, a map from a ticket label to a base branch, unset by default.
- `do` and intake cut a task whose ticket carries a mapped label from that branch; its request targets it.
- A base typed with `do ABC-42 from <branch>` wins; `maxTasks` is unchanged.
- Three scenarios of the spec merge into their neighbours, no fact lost, to hold the page budget.

## Capabilities

### Modified Capabilities

- `task-start`: A task starts on its own branch in its own worktree.
