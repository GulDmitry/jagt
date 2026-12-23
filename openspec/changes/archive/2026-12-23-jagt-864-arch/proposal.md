## Why

A task's budget stop ran from a job of its own, so two writers stopped tasks; `ToolFailure` and `ToolRefusal` saw each other.

## What Changes

- The reconcile job stops a task past a `perTask` limit, as it does every other stop.
- `ToolFailures` reads the failure off what a handler threw.

## Capabilities

### Modified Capabilities

- `usage-limits`: the budget stop is the reconcile job's.
- `protocol`: the refusal reader is `ToolFailures`.
