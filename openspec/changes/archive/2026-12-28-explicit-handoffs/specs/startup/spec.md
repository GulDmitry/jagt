## MODIFIED Requirements

### Requirement: The steps the Master leaves you are checked at start
`roles.master.mine` SHALL name only `task/master/MasterRight` steps, `TaskAction` ids or `GlobalCommand` ids (`command/master/MasterMineCheck`),
and in `act` `deploy` and `revert` both or neither (`startup/role/MasterCheck`); else, or `mode`, `mine` or `tracker.mode` unset or blank, the start
SHALL be refused. In `act` a step only a human can take SHALL wait on one only where `mine` names its right (`startup/role/MasterCheck`).
#### Scenario: A misspelled step
- **WHEN** `mine` names a word that is no step and no verb, or `mode`, `mine` or `tracker.mode` is unset - **THEN** the start is refused, naming the words or the key
#### Scenario: A blank mode is refused
- **WHEN** `mode` or `tracker.mode` is blank, as a bare `off` reads **THEN** the start is refused naming the key and `act`, `judge`, `"off"`
#### Scenario: Keeping deploy but not revert
- **WHEN** `roles.master.mine` names `deploy` without `revert` in `act` **THEN** the start is refused: both write the same shared branch
#### Scenario: A wait mine does not name
- **WHEN** `deploy.requireApproval` is true but not `approve`, or `usageLimits.wakeOnReset` false but not `lift` **THEN** it is refused naming both
