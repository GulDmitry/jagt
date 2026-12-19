## Why

A session that rebased onto another branch without calling `retarget_task` was told at ship to merge into the configured
base, so its request targeted the wrong branch and carried the other branch's commits.

## What Changes

- Before it relays, ship reads each repository's HEAD and refuses when HEAD holds commits, or patch-id copies of them,
  of a remote branch the ship target lacks and that is not the task's own branch.
- A base recorded by `retarget_task` is the target, so it passes.

## Capabilities

### New Capabilities

### Modified Capabilities

- `git`: a ship refuses a HEAD standing on an unrecorded base.
