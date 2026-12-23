## Why

A verification failing twice on one tree because the environment is wrong (database not reset, stack not up, variable unset, registry credential refused) stopped the task as `UNCHANGED_FAILURE`, which waits for a lift and says nothing of the fix.

## What Changes

- `EnvironmentFault` reads the failed output; `VerificationEffect` asks one question with the fix instead of setting the stop.

## Capabilities

### Modified Capabilities

- `infra-wait`: an environment failure is a question, not an `UNCHANGED_FAILURE` stop.
