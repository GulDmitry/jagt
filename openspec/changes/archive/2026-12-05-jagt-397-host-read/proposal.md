## Why

The round record stopped a task on its third read that could not list the checks, deciding a stop beside the reconcile
job; decision 0260 puts every such stop in the reconcile job's step rows.

## What Changes

- A read that cannot list a request's checks stamps the host read's beat once per request; a listed read ends it and a
  lift counts it afresh.
- Unread past three of the longest poll cadences, the host read row stops the task on `CHECKS`, quoting the reads'
  causes; the next read listing the checks not red ends it.
- While jagt's own reach is lost, the host read's clock is held.

## Capabilities

### New Capabilities

### Modified Capabilities

- `task-stops`: `CHECKS` is counted by time unread on the host read row, held while jagt's reach is lost.
