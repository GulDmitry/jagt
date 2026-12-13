## MODIFIED Requirements

### Requirement: A hand-back waits at VERIFYING
`ReportRules.reported` SHALL redirect a hand-back owing a verification run to `VERIFYING`; no action leads there and no agent may report it.
`VerifyJob` runs the command: green reaches the human, red MUST go back to the session with the output. `StageStatuses.awaitingVerification` keeps the
watchdog off that silence. A run's start SHALL be the beat of the reconcile job's verification row, its deadline the longest project's `verifyMinutes`
plus one watchdog wait.
#### Scenario: A verification run
- **WHEN** `verifyCommand` and the probes run on a task at `VERIFYING`
- **THEN** green lands `REVIEW_PENDING` and runs no more; red goes to the session, not you
- **WHEN** a hand-back is `VERIFYING` and the Master runs
- **THEN** you and the session hear: verification first, then the Master
#### Scenario: A verification lost to a restart
- **WHEN** ABC-42's run gave no verdict within its deadline
- **THEN** the reconcile job runs the verification once more
#### Scenario: A verification silent twice
- **WHEN** the second run gave no verdict either
- **THEN** ABC-42 lands `REVIEW_PENDING` and its line says `verification did not run`
