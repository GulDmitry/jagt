## Why

A verification run lost to a restart or silent past its deadline left a task at `VERIFYING` with nobody deciding, and
`VerifyJob` wrote the repeated-failure stop beside the reconcile job; decision 0260 puts both in the reconcile job's
verification row.

## What Changes

- A verification run's start is the row's beat; its deadline is the longest project `verifyMinutes` plus one watchdog wait.
- A run silent past it is run once more; silent twice, the task is handed to the human, saying the verification did not run.
- A failure repeating one already relayed is recorded by `VerifyJob`; the row stops the task on `UNCHANGED_FAILURE` or `BASE_RED`.

## Capabilities

### New Capabilities

### Modified Capabilities

- `task-flow`: the verification's lost run and its hand-back.
- `task-stops`: the reconcile job sets `UNCHANGED_FAILURE` and `BASE_RED`.
