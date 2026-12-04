## MODIFIED Requirements

### Requirement: In act the Master moves for you
With `roles.master.mode: act` the Master SHALL ship a `ready` round, approve a plan that holds as `approve-plan` does, and answer a question. It
SHALL press `add-repo` for a repository a session asked for (`MasterRepoJob`) and deploy a `REVIEWED` or `APPROVED` task once (`MasterDeployJob`).
It SHALL deploy nothing while checks nobody ran stand. It SHALL decide a stop for a suspected loop ([task-stops](../task-stops/spec.md));
`mine: [lift]` keeps it yours. Unset, the mode is `act`.
#### Scenario: A hand-back waits for the pre-ship read
- **WHEN** a hand-back has nothing new to ship, or its pre-ship read has not read its tree
- **THEN** it presses nothing; the read recorded makes it press once
