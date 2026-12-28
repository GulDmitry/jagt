## MODIFIED Requirements

### Requirement: A task is in one of fourteen statuses
A task SHALL be: `NEW` nothing reported; `PLAN_PENDING` a plan waits for you; `IN_PROGRESS` the agent works; `VERIFYING` jagt runs the project's
command; `REVIEW_PENDING` back with the human; `SHIPPING` a push in flight; `CI_POLLING` a round open; `CI_FAILED` checks red; `REVIEWED` nothing
unresolved, CI green, unapproved; `APPROVED` by a human; `DEPLOY_CONFLICT` resolved in the deploy worktree; `DEPLOYED` live on the deploy branch;
`REVERTED` deploy out, branch and commits kept; `DONE` closed.
#### Scenario: Nothing reported
- **WHEN** the agent has reported nothing **THEN** the task is `NEW`

### Requirement: Door one runs an action
`flow/FlowEngine.run` SHALL check the rules, run the action's `flow/capability/TaskCapability`, write the table's status for `capability/Outcome`.
#### Scenario: A verb runs
- **WHEN** an allowed action finishes **THEN** its outcome sets the status
