## Why

A stop owed to the reconcile job replaced one already owed, so the first fact was lost before the job wrote it.

## What Changes

- Every stop owed stays until the reconcile job writes it, oldest first.

## Capabilities

### New Capabilities

### Modified Capabilities

- `task-flow`: the judge round row keeps every owed stop fact.
