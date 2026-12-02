# task-flow Specification

## Purpose

A task's life: which status allows which action and where each outcome leads; how it starts is [task-start](../task-start/spec.md)'s.

## Requirements

### Requirement: One table owns the life of a task
`flow/TaskChart` SHALL hold, as one compiler-checked statechart, which statuses allow which action and what each outcome leads to; `flow/FlowRules`
answers from it. Its guard MUST read `flow/capability/Facts`: an open request, a request found merged, a live deploy, and a liveness probe
the projection passes as "no" (a spawn per row).
#### Scenario: An action is asked
- **WHEN** an action is asked
- **THEN** `FlowRules` allows or refuses it: `ship` is refused once git found every request of ABC-42 merged, !571 included

### Requirement: Fourteen statuses
A task SHALL be: `NEW` nothing reported; `PLAN_PENDING` a plan waits for you; `IN_PROGRESS` the agent works; `VERIFYING` jagt runs the project's
command; `REVIEW_PENDING` back with the human; `SHIPPING` a push in flight; `CI_POLLING` a round open; `CI_FAILED` checks red; `REVIEWED` nothing
unresolved, CI green, unapproved; `APPROVED` by a human; `DEPLOY_CONFLICT` resolved in the deploy worktree; `DEPLOYED` live on the deploy branch;
`REVERTED` deploy out, branch and commits kept; `DONE` closed.
#### Scenario: Nothing reported
- **WHEN** the agent has reported nothing
- **THEN** the task is `NEW`

### Requirement: The Master in act presses every verb but those mine names
The Master SHALL press every `TaskAction` where `roles.master.mode` is `act` and a Master case allows it ([master](../master/spec.md)); only
`roles.master.mine` keeps a verb from it (`CaseDoor.presses`), no table of verbs does.
#### Scenario: Closing a task
- **WHEN** the Master presses `done` and `mine` does not name it
- **THEN** the door admits it as a human's press, held to a Master case

### Requirement: Door one runs an action
`flow/FlowEngine.run` SHALL check the rules, run the action's `flow/capability/TaskCapability`, write the table's status for `capability/Outcome`.
#### Scenario: A verb runs
- **WHEN** an allowed action finishes
- **THEN** its outcome sets the status

### Requirement: Door two takes a reported status
`flow/FlowReports` SHALL take a status a session reports over MCP, refused unless `FlowRules.refusedReport` allows it. `REVIEWED` and `APPROVED`
MUST land only through `FlowReports.tick`. The refusal MUST own the reason the agent acts on: no task talks itself onto a shared branch, out of
one, closed, past its review. An outside system's plan gate is held the same way ([task-start](../task-start/spec.md)).
#### Scenario: A forbidden report
- **WHEN** `FlowRules.refusedReport` refuses an agent's report
- **THEN** the agent gets the reason
- **AND** a session reporting `APPROVED` is refused: only the tick lands it
- **AND** a `DEPLOYED` task's session reporting `SHIPPING` lands: it keeps working after the deploy, and a refusal errors every call

### Requirement: A silence that ended green lands where its facts say
`FlowReports.tick`, run by `ReconcileJob` alone, SHALL land `IN_PROGRESS`, `CI_POLLING`, `CI_FAILED`, `REVIEWED` or `APPROVED` on `APPROVED`
if approved, else `REVIEWED` ([0268](../../../docs/decisions/0268-a-status-lands-from-the-level-of-the-facts-never-from-the-reads-event.md)).
It needs no stop or question, plan open, turn closed, session idle, request open, head green, threads done, nothing unshipped.
A relayed turn SHALL close once its session halted, went quiet or passed `staleAfter`.
#### Scenario: A session goes silent after a retry
- **WHEN** ABC-42 stands `CI_POLLING` unapproved, its session idle after a "retry", checks green on its head, nothing unresolved
- **THEN** the next tick lands `REVIEWED`; a thread unresolved or never read, or a turn relayed to an idle session, holds it
#### Scenario: A session ends its turn with new work unshipped
- **WHEN** ABC-42 was deployed, its session reported `IN_PROGRESS` with an uncommitted edit, ended its turn, checks green on the pushed head
- **THEN** the next tick keeps `IN_PROGRESS`: uncommitted changes, an unpushed head or a worktree git cannot read all hold it

### Requirement: A hand-back waits at VERIFYING
`FlowRules.reported` SHALL redirect a hand-back owing a verification run to `VERIFYING`; no action leads there and no agent may report it.
`VerifyJob` runs the command: green reaches the human, red MUST go back to the session with the output. `FlowRules.awaitingVerification` keeps the
watchdog off that silence.
#### Scenario: A verification run
- **WHEN** `verifyCommand` and the probes run on a task at `VERIFYING`
- **THEN** green lands `REVIEW_PENDING` and runs no more; red goes to the session, not you
- **WHEN** a hand-back is `VERIFYING` and the Master runs
- **THEN** you and the session hear: verification first, then the Master

### Requirement: A project bounds its verify command
The verify command SHALL be stopped after the project's `verifyMinutes`, twenty minutes where none is written or it is not positive.
#### Scenario: A project with a limit
- **WHEN** a project has `verifyMinutes: 5` and its verify command runs at `VERIFYING`
- **THEN** the command is stopped after 5 minutes
#### Scenario: A project with no limit
- **WHEN** a project has no `verifyMinutes`
- **THEN** its verify command is stopped after 20 minutes

### Requirement: In act a deploy conflict is the session's
`DeployConflictJob` SHALL hand the session the conflict's worktree once per press, its own in its brief and its CLI (`AgentRuntime.admit`); staged
in full it MUST finish the press, `deploy` or `revert` ([0013](../../../docs/decisions/0013-a-deploy-conflict-is-the-sessions-in-act.md)).
#### Scenario: A conflict where the Master acts
- **WHEN** the session stages its resolution in full
- **THEN** jagt finishes the deploy; ABC-42 stopped meanwhile: nothing is pressed, the log says so once (restarts too), the lift's tick finishes it

### Requirement: A stalled deploy conflict is the human's
A handed conflict unchanged for `conflictStallMinutes` SHALL go to the Master first where it answers: `act`, `answer` not kept by the human, task
not stopped, no question standing. The stall becomes the session's `QUESTION` at `DEPLOY_CONFLICT`, answered by the Master as any question is
([0134](../../../docs/decisions/0134-a-stalled-deploy-conflict-asks-the-master-first.md)). The `Conflict` SHALL record that it was asked, and the
stall clock restarts then.
#### Scenario: A conflict nobody works, where the Master answers
- **WHEN** ABC-42's deploy worktree has not changed for `conflictStallMinutes` and the Master acts
- **THEN** no banner: ABC-42's report is a `QUESTION` naming the paths unmerged, its worktree and since when, and the Master answers it
- **AND** the answer is relayed to the same session, and a restart in between asks nothing again

### Requirement: A stall the Master does not settle is told to the human
A stall after the Master was asked, or one where the Master does not answer, SHALL tell the human once per stall. A worktree moved since the last
telling makes the next stall a new one. Its card SHALL name the paths unmerged, where and since when, across a restart (its `Conflict`,
[0063](../../../docs/decisions/0063-a-stalled-deploy-conflict-is-the-humans.md)); a status past it clears it.
#### Scenario: The Master's question goes unanswered or the worktree stays unchanged
- **WHEN** the worktree has not changed for `conflictStallMinutes` since the Master was asked
- **THEN** one banner, and the card says NEEDS YOU with its unmerged paths, its worktree and since when
#### Scenario: A conflict nobody works
- **WHEN** ABC-42's deploy worktree has not changed for `conflictStallMinutes` and the Master does not answer (`judge`)
- **THEN** one banner, and the card says NEEDS YOU with its unmerged paths, its worktree and since when
#### Scenario: A conflict worked after the human was told, then left again
- **WHEN** ABC-42's deploy worktree moved after the banner, then has not changed for `conflictStallMinutes`
- **THEN** one more banner, and the card says NEEDS YOU again

### Requirement: Statuses a report cannot move
A status a human owns SHALL be held, not refused: `FlowRules.reported` keeps `REVERTED`, and `DEPLOY_CONFLICT` until deployed: refusing errors every
call of that session. Its card SHALL keep the status's line (`FlowRules.holdsItsLine`), the report's logged; a question alone reaches it, until the
next report.
#### Scenario: A report at a held status
- **WHEN** a `DEPLOY_CONFLICT` task's agent reports `no changes`
- **THEN** the task stays and its card keeps the conflict, the report's line logged

### Requirement: A follow-up request after a merged one
A task needing more work after its request merged SHALL go back to `IN_PROGRESS`; its next ship's request replaces the merged one.
#### Scenario: A follow-up request after a merged one
- **WHEN** ABC-42's request !1 merged, the task is `DEPLOYED` or `REVIEWED`, and more work is needed
- **THEN** the task is `IN_PROGRESS`; its next ship opens !2 from the same branch and target, a stop counted on !1 lifts, auto-review reads !2

### Requirement: Nothing below flow decides a status
A capability SHALL report `OK` / `RELAYED` / `CONFLICT` / `PARTIAL` / `GONE` plus the sentence and the stamp, so work serves several statuses. Its
sentence MAY name the status; nothing parses it. `withStatus` MUST appear only in `flow/` and its implementing record. `PARTIAL` SHALL be the one
refusing outcome, stamped on the task first and thrown second: half a change is recorded.
#### Scenario: Half a change lands
- **WHEN** a capability returns `PARTIAL`
- **THEN** the task is stamped, then it throws

### Requirement: A closed request takes its repository out of the task
Where a task holds several repositories and the host says one's request was closed unmerged, that repository SHALL leave the task: its checkout is
removed, its branch kept, the session told in one line, and the sweep judges the others in the same pass. A task's only repository and its primary
repository stay, and the sweep calls the request gone, naming it; a request the host says does not exist is called gone the same way and its
repository stays.
#### Scenario: One of three requests closed
- **WHEN** ABC-42 spans `alpha`, `beta` and `gamma`, and the host says `beta`'s request was closed unmerged
- **THEN** `beta` leaves the task, its checkout removed and its branch kept, and the session is told which repository left and why
- **AND** the round is the request of `alpha` and `gamma`; `deploy` and the card never name `beta` again
#### Scenario: The only repository closed
- **WHEN** ABC-42 holds `alpha` alone and the host says its request was closed unmerged
- **THEN** the sweep calls it gone, naming the request
#### Scenario: A request that does not exist
- **WHEN** ABC-42 spans `alpha` and `beta` and the host says `beta`'s request does not exist
- **THEN** the sweep calls it gone, and `beta` stays in the task
#### Scenario: The primary request closed
- **WHEN** ABC-42 spans `alpha` and `beta`, `alpha` primary, and the host says `alpha`'s request was closed unmerged
- **THEN** `alpha` stays in the task with its checkout, and the sweep calls it gone, naming the request
#### Scenario: A repository already landed
- **WHEN** `beta` was deployed, then its request reads closed
- **THEN** `beta` stays in the deployment's record, so `revert` still covers it

### Requirement: The repository a deploy was handed back on leaves with its closed request
The repository a deploy was handed back on for its merge SHALL leave the record when its request closes, its deploy worktree removed.
The task stays `DEPLOY_CONFLICT` while a repository has landed and repositories after it are unpushed, and the next `deploy` lands them. Where
nothing landed, the task returns to `REVIEWED` and `deploy` is offered again. A repository that landed never leaves the record: `revert` covers it.
#### Scenario: The repository a deploy waits on closed
- **WHEN** ABC-42 spans `alpha`, `beta` and `gamma`, all landed, and `beta`'s pipeline went red, so the task stands in `DEPLOY_CONFLICT`
- **AND** the host says `beta`'s request was closed unmerged
- **THEN** `beta` stays in the task and the deployment's record, and the sweep calls its request gone, naming it
- **AND** the task stays `DEPLOY_CONFLICT`, and `revert` covers `alpha`, `beta` and `gamma`
#### Scenario: The repository a deploy's merge conflicted on closed
- **WHEN** ABC-42 spans `alpha`, `beta` and `gamma`, `alpha` landed and `beta`'s merge conflicted, so the task stands in `DEPLOY_CONFLICT`
- **AND** the host says `beta`'s request was closed unmerged
- **THEN** `beta` leaves the task and the deployment's record, its deploy worktree removed
- **AND** the task stays `DEPLOY_CONFLICT`, `gamma` unpushed, until `deploy` is pressed, which lands `gamma` after `alpha`
#### Scenario: The repository a deploy's merge conflicted on closed, nothing landed
- **WHEN** ABC-42 spans `alpha` and `beta`, neither landed and `beta`'s merge conflicted, so the task stands in `DEPLOY_CONFLICT`
- **AND** the host says `beta`'s request was closed unmerged
- **THEN** `beta` leaves the task and the deployment's record, and the task is `REVIEWED` with `deploy` offered again

### Requirement: A read lands only on the generation it was taken at
A fact read from outside SHALL carry the generation it was taken at, as its read began: the session's start count, the head tip, the requests
linked or the deploy commit. The reducer MUST drop one the task has since moved past, state unchanged, and log `read dropped stale` with its kind.
#### Scenario: A sign read before the session started over
- **WHEN** a read of ABC-42's session lands after the session started over
- **THEN** it is dropped, the new session's record unchanged, and the next read takes its place

### Requirement: Every kind of move has a class in every state
`flow/MoveClasses` SHALL name the regions each kind of move concerns. Each state of them MUST take it by an edge, ignore it with its why or
refuse it under a name. Else building fails, naming both ([0264](../../../docs/decisions/0264-a-move-has-a-declared-class-in-every-state.md)).
A fact move meeting a state with no class SHALL log `move unclassified` and mark the board's head; a claim or a press MUST be refused.
#### Scenario: A state with no class
- **WHEN** a kind of move has no edge and no declaration for a state of a region it is addressed to
- **THEN** building fails with `move Reported has no class in state lifecycle.DONE`
- **AND** a fact met in production without one is logged and marks the head, taking what edges it has

### Requirement: A round read writes facts only
A round read SHALL record checks, approval, head and threads, and land no status. The tick lands what they say, whatever a session reported.
Red head checks SHALL land a task waiting on the host on `CI_FAILED`, threads resolved and no rerun armed.
A stop ending on a host read SHALL end on the tick once the stored checks are listed and not red.
#### Scenario: Facts outrank a report
- **WHEN** ABC-42's session reports `CI_POLLING` while its checks read red on its head
- **THEN** the next tick lands `CI_FAILED` again
- **WHEN** a poll reads ABC-42 green while it asks a `QUESTION`
- **THEN** the question keeps asking, the question on the card
- **WHEN** ABC-42 stopped on checks it could not read, and they then read green
- **THEN** the next tick ends the stop and lands `REVIEWED`
