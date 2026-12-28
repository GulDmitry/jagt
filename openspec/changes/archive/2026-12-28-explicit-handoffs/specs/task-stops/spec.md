## MODIFIED Requirements

### Requirement: Your lift ends the stop
A human's `lift` or `deploy` SHALL clear a stop and restart its count. `CHECKS` and `INFRA` SHALL also end on a read listing the checks not
red ([infra-wait](../infra-wait/spec.md)). The reconcile job sets `INFRA` after two reruns, `UNCHANGED_FAILURE` or `BASE_RED` on a repeated
failure, and `MISS` or `ACCEPTANCE_*` from facts. A `lift` at `VERIFYING` ends a failure stop. Only SHIPS, STALLED, CHECKS, UNCHANGED_FAILURE
and INFRA stops count on a request; others stand.
#### Scenario: A new request replaces the one the stop was counted on
- **WHEN** ABC-42 was stopped on !571 and opens !573 **THEN** the stop lifts, the count restarts, the sweep reads !573, the log says `stop lifted` with `cause=new request`
#### Scenario: A stop on the usage limit ends on its reset
- **WHEN** ABC-42 stands `USAGE_LIMIT` on a `rate-limit-error` turn and its 5h window reset a minute ago **THEN** the next beat ends the stop
#### Scenario: Checks no read lists stop the task
- **WHEN** no read lists ABC-42's checks for three of its longest poll cadences
- **THEN** it stops on `CHECKS` quoting each cause the reads gave, the next read listing them not red ends it; a lost reach holds that clock
#### Scenario: A step no one holds
- **WHEN** the Master cannot settle ABC-42's question, `mine` keeping no `answer`
- **THEN** it stops `UNOWNED` naming `answer`, told to `stopped-unowned`; the session's next report or `mine: [answer]` ends it

### Requirement: In act the Master decides a stop for a suspected loop
In `act` without `lift` in `mine`, a STALLED, SHIPS, ROUNDS, PACE, UNCHANGED_FAILURE or SILENT stop SHALL be asked of the Master once
(`MasterStopJob`). Its first line decides: `lift: <reason>` lifts; `return: <instruction>` lifts and answers the session; `human: <why>`, or
an unclear first line asked twice, leaves it; a stop a read ends ends on it. A stop left SHALL stand `UNOWNED` naming `lift` in place, keeping
its own kind's lift, ended by your lift or the session's next report.
#### Scenario: A looping task goes on
- **WHEN** the Master answers ABC-42's ROUNDS stop `lift: each round answered a new report` **THEN** it lifts as the Master's, its count anew
#### Scenario: The Master returns the task
- **WHEN** it answers `return: fix the fixture, not the test`, no plan waiting **THEN** the stop is lifted, the session told it as an answer
#### Scenario: The stop the Master leaves
- **WHEN** it answers `human: the tree is yours to judge`, or answers nothing usable twice
- **THEN** the stop stands `UNOWNED` naming `lift` with its why, told to `stopped-unowned`, and the Master is not asked again
- **AND** a stop left on UNCHANGED_FAILURE still starts the session on the next rung at your `lift`
#### Scenario: The stop stays yours
- **WHEN** the stop is a PAUSE, a MISS or an ACCEPTANCE_FAILED **THEN** the card keeps `lift the stop` and the Master is not asked
#### Scenario: One lift between yours
- **WHEN** the Master lifted ABC-42's stop and the task stops again before your lift or deploy
- **THEN** that stop stands `UNOWNED` naming `lift`: the Master lifts one stop per task between your lifts or deploys
- **AND** your lift or deploy restores the Master's one, a deploy too where no stop stands
#### Scenario: The Master holds the stop
- **WHEN** ABC-42 stops on ROUNDS in `act` and the Master was not yet asked
- **THEN** the card is the Master's: `master review`, no badge, `lift` still offered, and nobody is pinged or notified of the stop
#### Scenario: A task the Master left
- **WHEN** the Master left ABC-42 to you, or read its round, and the task stops **THEN** the stop is yours and the Master is not asked
