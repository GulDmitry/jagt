## Why

A `DEPLOYED` task with no deploy in flight waits for the done verb; the stuck read named it `NO_CEILING`.

## What Changes

- A task whose turn nobody holds (`DEPLOYED`) is not stuck.

## Capabilities

### Modified Capabilities

- `task-stops`: a deployed task resting until the done verb is never recorded in `stuck.jsonl`.
