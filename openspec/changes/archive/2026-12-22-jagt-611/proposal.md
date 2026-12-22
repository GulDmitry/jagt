## Why

A review round relayed while a deploy conflict stood handed to the session started it fresh on the round alone: the conflict brief left
`task_context.md`, the conflict stayed unmerged and the deploy never finished.

## What Changes

- A round relayed while the handed conflict stays unmerged goes below the conflict's brief on a fresh session, so the conflict comes first.
- A round relayed at `DEPLOY_CONFLICT` with the deploy worktree merged goes as before.

## Capabilities

### Modified Capabilities

- `task-flow`: the deploy-conflict requirement gains the round's order.

### New Capabilities

None.
