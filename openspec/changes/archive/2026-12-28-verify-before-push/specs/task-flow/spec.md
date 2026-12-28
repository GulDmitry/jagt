## MODIFIED Requirements

### Requirement: A hand-back waits at VERIFYING
`ReportRules.reported` SHALL redirect a report owing a verification run to `VERIFYING`: any hand-back, a ship or round from before it.
No action leads there, no agent reports it, and no push precedes a passed run. `VerifyJob` runs the command: green reaches the human, red
MUST go back to the session with its output. `StageStatuses.awaitingVerification` keeps the watchdog off. A run's start SHALL be the
verification row's beat; its deadline, the longest `verifyMinutes` plus a watchdog wait.
#### Scenario: A verification run
- **WHEN** `verifyCommand` and the probes run at `VERIFYING`
- **THEN** green lands `REVIEW_PENDING` and runs no more; red goes to the session, not you; each run logs its `exit` and `tookMs`
- **WHEN** a hand-back is `VERIFYING` and the Master runs **THEN** you and the session hear: verification first, then the Master
- **WHEN** ABC-42 reports `SHIPPING` or `CI_POLLING` from `IN_PROGRESS` owing a run **THEN** it waits at `VERIFYING`; owing none, it lands as reported
#### Scenario: A verification lost to a restart, or silent twice
- **WHEN** ABC-42's run gave no verdict within its deadline **THEN** the reconcile job runs the verification once more
- **WHEN** the second run gave no verdict either **THEN** ABC-42 lands `REVIEW_PENDING` and its line says `verification did not run`
