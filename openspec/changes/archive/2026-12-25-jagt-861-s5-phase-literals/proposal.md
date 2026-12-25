## Why

The chart's session region named every `SessionPhase` value itself, 18 literals outside `flow/session`, so the chart and `Liveness.phase`
could disagree on one session ([0316](../../../docs/decisions/0316-session-liveness-is-one-value-derived-from-signs.md)).

## What Changes

- `SessionPhase.initial`, `after` and `afterRead` give the chart its edges; `SessionRegions` names no phase.
- Row `phase-literals-outside-liveness` falls from 18 to 0.
- Property `phase-is-a-function-of-signs`: signs of one instant, in any order, give one phase; a replaced session's signs change none.
