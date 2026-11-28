## ADDED Requirements

### Requirement: A silence that ended green lands where its facts say
`FlowReports.tick`, run by `ReconcileJob` alone, SHALL land `IN_PROGRESS` on `REVIEWED`, or `APPROVED` once approved
([0268](../../../docs/decisions/0268-a-status-lands-from-the-level-of-the-facts-never-from-the-reads-event.md)). It needs no stop, a closed turn,
no working session, no question, an open request, checks green on the pushed head. A relayed turn SHALL close on that tick once its session
halted or went quiet after it, or signed nothing for `staleAfter`.
#### Scenario: A session goes silent after a retry
- **WHEN** ABC-42's session answers "retry", goes idle, and the checks then read green on its head
- **THEN** the tick lands `REVIEWED` and the Master in act presses `deploy`; a turn relayed to an idle session lands nothing until it ends

## MODIFIED Requirements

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
MUST land only through `FlowReports.read`, the host's round read, or `FlowReports.tick`. The refusal MUST own the reason the agent acts on: no
task talks itself onto a shared branch, out of one, closed, past its review. An outside system's plan gate is held the same way
([task-start](../task-start/spec.md)).
#### Scenario: A forbidden report
- **WHEN** `FlowRules.refusedReport` refuses an agent's report
- **THEN** the agent gets the reason
- **AND** a session reporting `APPROVED` is refused: only the round read or the tick lands it
- **AND** a `DEPLOYED` task's session reporting `SHIPPING` lands: it keeps working after the deploy, and a refusal errors every call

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

### Requirement: A round read moves only a task waiting on the host or red
A round read MUST move only a task waiting on the host or red (`FlowRules.readLands`). It leaves every other status in place, its checks alone
updated: shipped work never goes back to approval, a session's work is never overwritten. It MUST leave a `QUESTION` or `PERMISSION` standing
(`FlowRules.standsThroughRead`): only the session's next report or a human answers it.
#### Scenario: A round read at another status
- **WHEN** a poll reads `APPROVED` past `DEPLOYED`
- **THEN** the task stays there
- **WHEN** a poll reads ABC-42 green
- **THEN** its `QUESTION` keeps asking, the question on the card
- **WHEN** a poll reads ABC-42 approved at `IN_PROGRESS`
- **THEN** it stays there, its checks and approval recorded
- **WHEN** a poll reads a re-run `CI_FAILED` task green with nothing unresolved
- **THEN** it moves on as a `CI_POLLING` one, no session needed

### Requirement: Nothing below flow decides a status
A capability SHALL report `OK` / `RELAYED` / `CONFLICT` / `PARTIAL` / `GONE` plus the sentence and the stamp, so work serves several statuses. Its
sentence MAY name the status; nothing parses it. `withStatus` MUST appear only in `flow/` and its implementing record. `PARTIAL` SHALL be the one
refusing outcome, stamped on the task first and thrown second: half a change is recorded.
#### Scenario: Half a change lands
- **WHEN** a capability returns `PARTIAL`
- **THEN** the task is stamped, then it throws

### Requirement: A read lands only on the generation it was taken at
A fact read from outside SHALL carry the generation it was taken at, as its read began: the session's start count, the head tip, the requests
linked or the deploy commit. The reducer MUST drop one the task has since moved past, state unchanged, and log `read dropped stale` with its kind.
#### Scenario: A sign read before the session started over
- **WHEN** a read of ABC-42's session lands after the session started over
- **THEN** it is dropped, the new session's record unchanged, and the next read takes its place
