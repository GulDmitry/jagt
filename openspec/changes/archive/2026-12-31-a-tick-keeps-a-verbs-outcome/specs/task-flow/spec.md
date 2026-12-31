## MODIFIED Requirements

### Requirement: Door one runs an action
`flow/FlowEngine.run` SHALL check the rules, run the action's `flow/capability/TaskCapability`, write the table's status for `capability/Outcome`.
Unless relayed, an outcome SHALL replace a status landed while the work ran. One a report landed or restated, or no edge leads on from, SHALL stand.
#### Scenario: A verb runs
- **WHEN** an allowed action finishes **THEN** its outcome sets the status
#### Scenario: A status lands while a verb runs
- **WHEN** a tick lands a status while ABC-42's `deploy` or `revert` runs, which then ends or conflicts **THEN** the verb's status replaces the tick's
- **WHEN** ABC-42's session reports a status while its `revert` runs, or a tick lands one while its `ship` is relayed **THEN** that status stands

### Requirement: Door two takes a reported status
`flow/FlowReports` SHALL take a status a session reports over MCP, refused unless `ReportRules.refusedReport` allows it. `REVIEWED` and `APPROVED`
MUST land only through `Reconciliations.reconcile`. The refusal MUST own the reason the agent acts on: no task talks itself onto a shared
branch, out of one, closed, past its review. An outside system's plan gate is held the same way ([task-start](../task-start/spec.md)).
#### Scenario: A forbidden report
- **WHEN** `ReportRules.refusedReport` refuses an agent's report **THEN** the agent gets the reason
- **AND** a session reporting `APPROVED` is refused: only the tick lands it
- **AND** a `DEPLOYED` task's session reporting `SHIPPING` lands: it keeps working after the deploy, and a refusal errors every call

### Requirement: A report cannot move a status a human owns
A status a human owns SHALL be held, not refused: `ReportRules.reported` keeps `REVERTED`, and `DEPLOY_CONFLICT` until deployed: refusing errors every
call of that session. Its card SHALL keep that line (`StatusSets.holdsItsLine`), the report logged; a question alone reaches it until the next report.
#### Scenario: A report at a held status
- **WHEN** a `DEPLOY_CONFLICT` task's agent reports `no changes` **THEN** the task stays and its card keeps the conflict, the report's line logged

### Requirement: A judge round claim is undone and claimed once
A headless role's claim SHALL stamp the reconcile job's judge round beat.
Past its ceiling unanswered, the reconcile job SHALL undo the claim and write it once more; past the next, the Master SHALL leave it to the human.
A miss or an acceptance stop SHALL be recorded as a fact the reconcile job stops the task on; every fact owed SHALL stay until written, oldest first.
#### Scenario: A claim unanswered past its ceiling, a miss or a failed check
- **WHEN** ABC-42's claim a headless role wrote is unanswered past its ceiling **THEN** the reconcile job undoes it and claims once more
- **WHEN** the claim is still unanswered past the next ceiling **THEN** the Master leaves the judge round to the human and the turn is theirs
- **WHEN** no case sends a step at ABC-42's status, and then acceptance fails or lacks an input, before the next tick
- **THEN** both facts are recorded; the reconcile job stops the task on the first and the second stays owed
