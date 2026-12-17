## MODIFIED Requirements

### Requirement: Your lift ends the stop
A human's `lift` or `deploy` SHALL clear it, and a new
request replacing the one the stop was counted on SHALL too. The count starts anew. A stop an outside condition set (`CHECKS`, `INFRA`) SHALL also
end on a read listing the task's checks not red ([infra-wait](../infra-wait/spec.md)); the reconcile job sets `INFRA` once two reruns are spent,
and `UNCHANGED_FAILURE` and `BASE_RED` where a verification fails again on the tree it failed on. A `lift` at `VERIFYING` SHALL end that repeat
too, so the next verification is read afresh.
Only SHIPS, STALLED, CHECKS, UNCHANGED_FAILURE and INFRA stops are counted on a request; the others SHALL stand.
#### Scenario: A new request replaces the one the stop was counted on
- **WHEN** ABC-42 was stopped on !571 and opens !573
- **THEN** the stop lifts, the count restarts, the sweep reads !573, and the log says `stop lifted` with `cause=new request`
#### Scenario: Checks no read lists stop the task
- **WHEN** no read lists ABC-42's checks for three of its longest poll cadences
- **THEN** it stops on `CHECKS` quoting each cause the reads gave, and the next read listing them not red ends it
- **AND** while jagt's own reach is lost that clock is held
