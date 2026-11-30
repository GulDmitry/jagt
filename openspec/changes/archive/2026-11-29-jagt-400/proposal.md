## Why

A read edge fires on the read's event: a task at `CI_POLLING` whose green read was missed never lands, its deploy never offered.

## What Changes

- The tick lands `CI_POLLING`, `CI_FAILED`, `REVIEWED` and `APPROVED` as well as `IN_PROGRESS`, where checks, approval, request and
  threads say.
- A listed round read stores the unresolved threads it counted; a count never read holds the tick.

## Capabilities

### New Capabilities

### Modified Capabilities

- `task-flow`: the tick lands every delivery status where its facts say, threads included.
