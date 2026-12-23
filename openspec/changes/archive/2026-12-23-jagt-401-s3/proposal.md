## Why

A task that waits for nothing leaves no stop, so no record names it; the refresh's behaviour gate reads `stops.jsonl` alone.

## What Changes

- The reconcile job appends one line to `stuck.jsonl` for each task found stuck, once per status and `since`.

## Capabilities

### Modified Capabilities

- `task-stops`: a task no clock, session or stop accounts for is recorded in `stuck.jsonl`.
