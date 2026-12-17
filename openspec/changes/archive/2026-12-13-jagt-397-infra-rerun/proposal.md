## Why

The infra retry job re-ran a pipeline beside the reconcile job and a round read tripped its stop; decision 0260 puts
every such retry and stop in the reconcile job's step rows.

## What Changes

- The infra rerun row of the reconcile job re-runs a pipeline the host says died on infrastructure once its armed wait
  is over, twice at most; its beat is the armed retry, written by the reducer.
- With two reruns sent and the pipeline red again, the row stops the task on `INFRA`, quoting the job and its reason.
- The budget is two reruns, not one per configured wait; a lost reach of jagt's own holds the row's clock.

## Capabilities

### New Capabilities

### Modified Capabilities

- `infra-wait`: the rerun and its limit are the reconcile job's infra rerun row.
- `task-stops`: `INFRA` is set by the reconcile job once two reruns are spent.
