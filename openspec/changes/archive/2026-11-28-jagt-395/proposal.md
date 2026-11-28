## Why

A session retried a failed CI job and went silent; the pipeline turned green, yet the task stood `IN_PROGRESS` and the Master never deployed,
because a round read moves only the statuses `StatusSets.READ_FROM` names.

## What Changes

- `FlowReports.tick`, run by `ReconcileJob` alone, lands `IN_PROGRESS` on `REVIEWED` or `APPROVED` from the stored facts by eventless edges.
- A relayed turn closes on that tick once the session halted or went quiet after it opened, or signed nothing for `staleAfter`.

## Capabilities

### New Capabilities

### Modified Capabilities

- `task-flow`: a silence that ended green lands where its facts say; a relayed turn ends on the session's observed halt.
