## MODIFIED Requirements

### Requirement: Red checks are the session's
At `verifying` jagt SHALL run the project's `verifyCommand`, a red run going to the session, not you. A deployed change MUST be checked by its session
once per deploy, a failure its new round ([task-flow](../task-flow/spec.md)). In `act`, `CI_FAILED` and `DEPLOY_CONFLICT` SHALL be the
session's turn. `REVERTED` SHALL be yours only where `mine` keeps `revert` or `replan`, or the Master does not act; else the task stops `UNOWNED` naming `replan`.
#### Scenario: A red verification
- **WHEN** the run goes red **THEN** the session gets it
#### Scenario: A status no right names
- **WHEN** ABC-42 is `CI_FAILED` or `DEPLOY_CONFLICT` in `act` **THEN** the session holds its turn, whatever `mine` names
- **WHEN** ABC-42 is reverted in `act` and `mine` names neither `revert` nor `replan` **THEN** nobody holds it and it stops `UNOWNED` naming `replan`
- **WHEN** `mine` names `replan` **THEN** `REVERTED` is your turn
