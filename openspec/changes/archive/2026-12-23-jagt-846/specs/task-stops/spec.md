## MODIFIED Requirements

### Requirement: Your lift ends the stop
A human's `lift` or `deploy` SHALL clear a stop and restart its count. `CHECKS` and `INFRA` SHALL also end on a read listing the checks not
red ([infra-wait](../infra-wait/spec.md)). The reconcile job sets `INFRA` after two reruns, `UNCHANGED_FAILURE` or `BASE_RED` on a repeated
failure, and `MISS` or `ACCEPTANCE_*` from facts. A `lift` at `VERIFYING` ends a failure stop. Only SHIPS, STALLED, CHECKS, UNCHANGED_FAILURE
and INFRA stops count on a request; others stand.
#### Scenario: A new request replaces the one the stop was counted on
- **WHEN** ABC-42 was stopped on !571 and opens !573
- **THEN** the stop lifts, the count restarts, the sweep reads !573, and the log says `stop lifted` with `cause=new request`
#### Scenario: A stop on the usage limit ends on its reset
- **WHEN** ABC-42 stands `USAGE_LIMIT` on a `rate-limit-error` turn and its 5h window reset a minute ago **THEN** the next beat ends the stop
#### Scenario: Checks no read lists stop the task
- **WHEN** no read lists ABC-42's checks for three of its longest poll cadences
- **THEN** it stops on `CHECKS` quoting each cause the reads gave, and the next read listing them not red ends it
- **AND** while jagt's own reach is lost that clock is held
