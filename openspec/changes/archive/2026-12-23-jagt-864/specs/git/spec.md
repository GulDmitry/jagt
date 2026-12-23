## MODIFIED Requirements
### Requirement: No verdict gates deploy
`FlowRules`' `DEPLOY` SHALL ask only for an open request naming a deploy branch, plus DEPLOY_CONFLICT;
NEW, PLAN_PENDING, IN_PROGRESS, VERIFYING, SHIPPING, REVERTED and DONE
are refused; `ship` still runs from DEPLOYED. The confirm's `project → branch` line comes from `TaskView.confirmations` (`TaskAction.confirmation`).
#### Scenario: Confirms and REVERTED
- **WHEN** you press Deploy **THEN** one `project → branch` line per repository, nothing else; Revert: its last deploy's branches
- **WHEN** a task is REVERTED: `focus`, then `ship` or `done` **THEN** no `deploy`: re-merging it brings nothing
