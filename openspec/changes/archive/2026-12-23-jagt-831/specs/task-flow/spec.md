## MODIFIED Requirements
### Requirement: A round read writes facts only
A round read SHALL record checks, approval, head and threads, and land no status. The tick lands what they say, whatever a session reported.
Red head checks SHALL land a task waiting on the host on `CI_FAILED`, threads resolved and no rerun armed.
A stop ending on a host read SHALL end on the tick once the stored checks are listed and not red.
#### Scenario: Facts outrank a report
- **WHEN** ABC-42's session reports `CI_POLLING` while its checks read red on its head **THEN** the next tick lands `CI_FAILED` again
- **WHEN** a poll reads ABC-42 green while it asks a `QUESTION` **THEN** the question keeps asking, the question on the card
- **WHEN** ABC-42 stopped on checks it could not read, and they then read green **THEN** the next tick ends the stop and lands `REVIEWED`

### Requirement: A hand-back waits at VERIFYING
`ReportRules.reported` SHALL redirect a hand-back owing a verification run to `VERIFYING`; no action leads there and no agent may report it.
`VerifyJob` runs the command: green reaches the human, red MUST go back to the session with the output. `StageStatuses.awaitingVerification` keeps the
watchdog off that silence. A run's start SHALL be the verification row's beat; its deadline, the longest `verifyMinutes` plus one watchdog wait.
#### Scenario: A verification run
- **WHEN** `verifyCommand` and the probes run on a task at `VERIFYING`
- **THEN** green lands `REVIEW_PENDING` and runs no more; red goes to the session, not you
- **WHEN** a hand-back is `VERIFYING` and the Master runs **THEN** you and the session hear: verification first, then the Master
#### Scenario: A verification lost to a restart, or silent twice
- **WHEN** ABC-42's run gave no verdict within its deadline **THEN** the reconcile job runs the verification once more
- **WHEN** the second run gave no verdict either **THEN** ABC-42 lands `REVIEW_PENDING` and its line says `verification did not run`

### Requirement: A project bounds its verify command
The verify command SHALL be stopped after the project's `verifyMinutes`, twenty minutes where none is written or it is not positive.
#### Scenario: A project with a limit, and one with none
- **WHEN** a project has `verifyMinutes: 5` and its verify command runs at `VERIFYING` **THEN** the command is stopped after 5 minutes
- **WHEN** a project has no `verifyMinutes` **THEN** its verify command is stopped after 20 minutes

## ADDED Requirements
### Requirement: A task of parts ends when every part ends
On approval of a plan with a `## Parts` block, `flow/` SHALL open a session per part whose `after` parts ended ([plan](../acceptance-probes/spec.md)).
A part SHALL end when its session hands back; the task SHALL move on as one when every part ended, and no part moves the task alone.
A part started fresh more often than `orchestrator.agent.freshStartCap` SHALL ask the human, naming its id and count; the others go on.
#### Scenario: Parts ending, one past the cap
- **WHEN** `p2` is `after: p1` and `p1` hands back **THEN** `p2`'s session opens; the task reaches `REVIEW_PENDING` once `p2` has handed back too
- **WHEN** `p1` was started fresh eleven times and the cap is `10` **THEN** `p1` asks the human naming `p1` and 11, and `p2` goes on
