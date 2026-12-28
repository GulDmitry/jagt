## MODIFIED Requirements
### Requirement: In act the Master moves for you
With `roles.master.mode: act` the Master SHALL ship a `ready` round, approve a plan that holds as `approve-plan` does, and answer a question. It SHALL
press `add-repo` for a repository a session asked for (`MasterRepoJob`) and deploy a `REVIEWED` or `APPROVED` task once (`MasterDeployJob`). It SHALL
deploy nothing while checks nobody ran stand. It SHALL decide a stop for a suspected loop ([task-stops](../task-stops/spec.md)). Unset, it is `act`.
#### Scenario: What it presses in act
- **WHEN** a write is drafted or a loop suspected **THEN** it presses `approve-post` or decides the stop unless `mine: [approve-post]`, `mine: [lift]`
- **WHEN** a task reaches `REVIEWED` or `APPROVED`
- **THEN** it deploys, never reverts, unless `mine: [deploy]`; unset is `mine: [scope, plan, replan, deploy, revert]`, `[]` hands it the press
- **WHEN** the press is refused, as a deploy of ABC-42 with no commit beyond dev, or ends with the outcome NOTHING
- **THEN** one WARN names the task, the verb and the cause, no ERROR; the other tasks of the tick are still served
- **WHEN** a hand-back has nothing new to ship: branch pushed unchanged, nothing uncommitted, no replies drafted
- **THEN** it waits on the request's checks (`CI_POLLING`), the next read lands `REVIEWED`, the Master deploys; unpushed or uncommitted work is due
- **WHEN** its pre-ship read is pending, or the replies drafted are held for you
- **THEN** it presses nothing and the task waits for you; the read recorded makes it press once; a standing cause logs once
- **WHEN** the task carries `unverified: [lint]` and no pipeline read on its head is green
- **THEN** neither the Master nor `deploy.onApproval` deploys it; a green read releases it, and your own `deploy` is the acceptance
- **WHEN** replies are drafted **THEN** it ships or holds as P1 to P5 and B1 of [review-actors](../review-actors/spec.md) say, by no rule of its own

