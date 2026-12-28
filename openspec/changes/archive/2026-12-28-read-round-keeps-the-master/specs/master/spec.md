## MODIFIED Requirements

### Requirement: In act the Master moves for you
With `roles.master.mode: act` the Master SHALL ship a `ready` round once its verification passed, approve a holding plan as `approve-plan`
does, and answer a question. It SHALL press `add-repo` for a repository a session asked for (`MasterRepoJob`) and deploy a `REVIEWED` or `APPROVED`
task once (`MasterDeployJob`). It SHALL deploy nothing while checks nobody ran stand. It SHALL decide a stop for a suspected loop
([task-stops](../task-stops/spec.md)). Unset, it is `act`.
#### Scenario: What it presses in act
- **WHEN** a write is drafted or a loop suspected **THEN** it presses `approve-post` or decides the stop unless `mine: [approve-post]`, `mine: [lift]`
- **WHEN** a task reaches `REVIEWED` or `APPROVED`
- **THEN** it deploys, never reverts, unless `mine: [deploy]`; unset is `mine: [scope, plan, replan, deploy, revert]`, `[]` hands it the press
- **WHEN** the press is refused, as a deploy of ABC-42 with no commit beyond dev, or ends with the outcome NOTHING
- **THEN** one WARN names the task, the verb and the cause, no ERROR; the other tasks of the tick are still served
- **WHEN** a hand-back has nothing new to ship: branch pushed unchanged, nothing uncommitted, no replies drafted, a request recorded
- **THEN** it waits on the request's checks (`CI_POLLING`), the next read lands `REVIEWED`, the Master deploys; unpushed or uncommitted work is due
- **WHEN** its pre-ship read is pending, the replies drafted are held for you, or nothing is new and no request is recorded
- **THEN** it presses nothing and the task waits for you; the read recorded makes it press once; a standing cause logs once
- **WHEN** the Master presses `ship` on ABC-42 at `VERIFYING` **THEN** `FlowRules` declines it until the run passed; your own `ship` goes through
- **WHEN** the task carries `unverified: [lint]` and no pipeline read on its head is green
- **THEN** neither the Master nor `deploy.onApproval` deploys it; a green read releases it, and your own `deploy` is the acceptance
- **WHEN** replies are drafted **THEN** it ships or holds as P1 to P5 and B1 of [review-actors](../review-actors/spec.md) say, by no rule of its own
#### Scenario: A verdict stands over ticks
- **WHEN** a verdict stands **THEN** `MasterReaction.react` alone decides what the Master does about it
  ([0378](../../../docs/decisions/0378-a-masters-reaction-to-a-standing-verdict-is-one-pure-function.md)), the jobs only execute it
- **WHEN** a verdict is read again on a later tick **THEN** the Master acts on it at most once per round; a ready ship is retried until it ships
- **WHEN** you keep a gate, the plan gate or `mine: [ship]` **THEN** no reaction of the Master presses it
- **WHEN** a verdict is unread **THEN** the Master moves no status and leaves the round to you
#### Scenario: A round read ready with the ship not kept is the Master's card
- **WHEN** the Master read a round `ready` and `mine` keeps no `ship` **THEN** the card stays the Master's, on the board and on the reconcile tick
- **WHEN** `mine: [ship]` **THEN** the round it read is yours
