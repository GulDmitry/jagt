# task-flow Specification

## Purpose
Holds a task's statuses, the actions each allows and where each outcome leads; read it before changing a status or a move.

## Requirements

### Requirement: One table owns the life of a task
`flow/TaskChart` SHALL hold, as one compiler-checked statechart, which statuses allow which action and what each outcome leads to; `flow/FlowRules`
answers from it. Its guard MUST read `flow/capability/Facts`: an open request, a request found merged, a live deploy, and a liveness probe
the projection passes as "no" (a spawn per row).
`TaskReducer` SHALL report every move it applies to `MoveJournal`, which appends it to `records/moves.jsonl`.
#### Scenario: An action is asked
- **WHEN** an action is asked **THEN** `FlowRules` allows or refuses it: `ship` is refused once git found every request of ABC-42 merged, !571 too
#### Scenario: A move is applied
- **WHEN** a move lands on ABC-42, an edge's or a triage, a telling, a thread read or a repo left, with no time
- **THEN** `moves.jsonl` gains one line stamped from the clock, and it reads back as the same move; a task with no alias adds none
- **AND** the journal is a record, read by no status ([0303](../../../docs/decisions/0303-every-applied-move-is-journalled-to-records-moves-jsonl.md))
#### Scenario: A recorded trail replays
- **WHEN** a trail's move gives an outcome its expectation lacks **THEN** the build fails naming the trail and the move (`TaskReducerTrailReplayTest`)

### Requirement: A task is in one of fourteen statuses
A task SHALL be: `NEW` nothing reported; `PLAN_PENDING` a plan waits for you; `IN_PROGRESS` the agent works; `VERIFYING` jagt runs the project's
command; `REVIEW_PENDING` back with the human; `SHIPPING` a push in flight; `CI_POLLING` a round open; `CI_FAILED` checks red; `REVIEWED` nothing
unresolved, CI green, unapproved; `APPROVED` by a human; `DEPLOY_CONFLICT` resolved in the deploy worktree; `DEPLOYED` live on the deploy branch;
`REVERTED` deploy out, branch and commits kept; `DONE` closed.
#### Scenario: Nothing reported
- **WHEN** the agent has reported nothing **THEN** the task is `NEW`

### Requirement: The Master in act presses every verb but those mine names
The Master SHALL press every `TaskAction` where `roles.master.mode` is `act` and a Master case allows it ([master](../master/spec.md)); only
`roles.master.mine` keeps a verb from it (`CaseDoor.presses`), no table of verbs does.
#### Scenario: Closing a task
- **WHEN** the Master presses `done` and `mine` does not name it **THEN** the door admits it as a human's press, held to a Master case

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

### Requirement: A silence that ended green lands where its facts say
`Reconciliations`, run by `ReconcileJob` alone, SHALL land `IN_PROGRESS`, `CI_POLLING`, `CI_FAILED`, `REVIEWED` or `APPROVED` on `APPROVED`
if approved, else `REVIEWED` ([0268](../../../docs/decisions/0268-a-status-lands-from-the-level-of-the-facts-never-from-the-reads-event.md)).
It needs no stop or question, plan open, turn closed, session idle, request open, head green, threads done, nothing unshipped.
A relayed turn SHALL close once its session halted, went quiet or passed `staleAfter`.
#### Scenario: A session goes silent after a retry, or ends its turn unshipped
- **WHEN** ABC-42 stands `CI_POLLING` unapproved, its session idle after a "retry", checks green on its head, nothing unresolved
- **THEN** the next tick lands `REVIEWED`; a thread unresolved or never read, or a turn relayed to an idle session, holds it
- **WHEN** ABC-42 at `CI_POLLING` ended its turn, a thread unresolved **THEN** no tick journals a `TurnClosed`: no status lands, the turn stays open
- **WHEN** ABC-42 was deployed, its session reported `IN_PROGRESS` with an uncommitted edit, ended its turn, checks green on the pushed head
- **THEN** the next tick keeps `IN_PROGRESS`: uncommitted changes, an unpushed head or a worktree git cannot read all hold it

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

### Requirement: A project bounds its verify command
The verify command SHALL be stopped after the project's `verifyMinutes`, twenty minutes where none is written or it is not positive.
#### Scenario: A project with a limit, and one with none
- **WHEN** a project has `verifyMinutes: 5` and its verify command runs at `VERIFYING` **THEN** the command is stopped after 5 minutes
- **WHEN** a project has no `verifyMinutes` **THEN** its verify command is stopped after 20 minutes

### Requirement: In act a deploy conflict is the session's
`DeployConflictJob` SHALL hand the session the conflict's worktree once per press, in its brief and its CLI (`AgentProvisioning.admit`);
staged in full it MUST finish the press, `deploy` or `revert` ([0013](../../../docs/decisions/0013-a-deploy-conflict-is-the-sessions-in-act.md)).
A resolution MUST keep both sides' changes, else the session reports `outcome=question`, taking no side.
A review round relayed meanwhile MUST go below the conflict's brief in `task_context.md`, the conflict first.
#### Scenario: A conflict where the Master acts
- **WHEN** a review round is relayed while ABC-42's conflict has unmerged paths, then the session stages its resolution in full
- **THEN** the round went below the conflict's brief, and jagt finishes the deploy
- **AND** ABC-42 stopped meanwhile: nothing is pressed, the log says so once (restarts too), the lift's tick finishes it
- **WHEN** another task's deployed change and ABC-42's set one value two ways
- **THEN** the session reports `question` naming the other task and takes neither side

### Requirement: A stalled deploy conflict is the human's
A handed conflict unchanged for `conflictStallMinutes` SHALL go to the Master first where it answers: `act`, `answer` not kept by the human, task not
stopped, no question standing. The stall becomes the session's `QUESTION` at `DEPLOY_CONFLICT`, answered by the Master as any question is
([0134](../../../docs/decisions/0134-a-stalled-deploy-conflict-asks-the-master-first.md)). The `Conflict` SHALL record the ask, restarting its clock.
#### Scenario: A conflict nobody works, where the Master answers
- **WHEN** ABC-42's deploy worktree, its commits and its pipeline have not changed for `conflictStallMinutes` and the Master acts
- **THEN** no banner: ABC-42's report is a `QUESTION` naming the paths unmerged, its worktree and since when, and the Master answers it
- **AND** the answer is relayed to the same session, and a restart in between asks nothing again

### Requirement: A stall the Master does not settle is told to the human
A stall after the Master was asked, or one it does not answer, SHALL tell you once per stall; in `act` with `answer` not kept it stops `UNOWNED`.
A worktree moved since the last telling makes the next stall new. Its card SHALL name the paths unmerged, where and since when, across a restart
(its `Conflict`, [0063](../../../docs/decisions/0063-a-stalled-deploy-conflict-is-the-humans.md)); a status past it clears it.
#### Scenario: A stall nobody settles
- **WHEN** ABC-42's deploy worktree has not changed for `conflictStallMinutes`, since the Master was asked or with the Master not answering (`judge`)
- **THEN** one banner, and the card says NEEDS YOU with its unmerged paths, its worktree and since when
- **WHEN** ABC-42's deploy worktree moved after the banner, then stood for `conflictStallMinutes` **THEN** one more banner, NEEDS YOU again
- **WHEN** the Master acts, `mine` keeps no `answer` and the stall outlives the Master's answer **THEN** ABC-42 stops `UNOWNED` naming `answer`

### Requirement: A report cannot move a status a human owns
A status a human owns SHALL be held, not refused: `ReportRules.reported` keeps `REVERTED`, and `DEPLOY_CONFLICT` until deployed: refusing errors every
call of that session. Its card SHALL keep that line (`StatusSets.holdsItsLine`), the report logged; a question alone reaches it until the next report.
#### Scenario: A report at a held status
- **WHEN** a `DEPLOY_CONFLICT` task's agent reports `no changes` **THEN** the task stays and its card keeps the conflict, the report's line logged

### Requirement: A follow-up request replaces a merged one
A task needing more work after its request merged SHALL go back to `IN_PROGRESS`; its next ship's request replaces the merged one.
#### Scenario: A follow-up request after a merged one
- **WHEN** ABC-42's request !1 merged, the task is `DEPLOYED` or `REVIEWED`, and more work is needed
- **THEN** the task is `IN_PROGRESS`; its next ship opens !2 from the same branch and target, a stop counted on !1 lifts, auto-review reads !2

### Requirement: Nothing below flow decides a status
A capability SHALL report `OK` / `RELAYED` / `CONFLICT` / `PARTIAL` / `GONE` plus the sentence and the stamp, so work serves several statuses. Its
sentence MAY name the status; nothing parses it. `withStatus` MUST appear only in `flow/` and its implementing record. `PARTIAL` SHALL be the one
refusing outcome, stamped on the task first and thrown second: half a change is recorded.
#### Scenario: Half a change lands
- **WHEN** a capability returns `PARTIAL` **THEN** the task is stamped, then it throws

### Requirement: A read lands only on the generation it was taken at
A fact read from outside SHALL carry the generation it was taken at, as its read began: the session's start count, the head tip, the requests
linked or the deploy commit. The reducer MUST drop one the task has since moved past, state unchanged, and log `read dropped stale` with its kind.
#### Scenario: A sign read before the session started over
- **WHEN** a read of ABC-42's session lands after the session started over
- **THEN** it is dropped, the new session's record unchanged, and the next read takes its place

### Requirement: Every kind of move has a class in every state
`flow/MoveClasses` SHALL name the regions each kind of move concerns. Each state of them MUST take it by an edge, ignore it with its why or refuse it
under a name. Else building fails, naming both ([0264](../../../docs/decisions/0264-a-move-has-a-declared-class-in-every-state.md)). A fact move
meeting a state with no class SHALL log `move unclassified` and mark the head; a claim or a press MUST be refused. A broken S1 or S5 SHALL log
`reducer invariant broken` and mark it, the write standing.
#### Scenario: A state with no class
- **WHEN** a kind of move has no edge and no declaration for a state of a region it is addressed to
- **THEN** building fails with `move Reported has no class in state lifecycle.DONE`
- **AND** a fact met in production without one is logged and marks the head, taking what edges it has
- **AND** a tick landing ABC-42, stopped by `ROUNDS`, breaks S5 (a stopped task takes only its stop's read): logged, head marked, status landed
- **AND** a step landing two statuses breaks S1 (a status change is one fired edge) the same way

### Requirement: A round read writes facts only
A round read SHALL record checks, approval, head and threads, and land no status. The tick lands what they say, whatever a session reported.
Red head checks SHALL land a task waiting on the host on `CI_FAILED`, threads resolved and no rerun armed.
A stop ending on a host read SHALL end on the tick once the stored checks are listed and not red.
#### Scenario: Facts outrank a report
- **WHEN** ABC-42's session reports `CI_POLLING` while its checks read red on its head **THEN** the next tick lands `CI_FAILED` again
- **WHEN** a poll reads ABC-42 green while it asks a `QUESTION` **THEN** the question keeps asking, the question on the card
- **WHEN** ABC-42 stopped on checks it could not read, and they then read green **THEN** the next tick ends the stop and lands `REVIEWED`

### Requirement: A refused read does not leave a question undecided
The Master answering a question SHALL read only the task's worktrees. A refused read SHALL NOT alone leave the answer undecided: what it read and
repo rules settle a technical choice, and the answer names what it could not read. Only one needing a human's fact or decision stays the human's.
#### Scenario: A read outside the task's worktrees is refused
- **WHEN** the Master answers ABC-42's question, one of its reads is refused, and what it read plus the rules settle it
- **THEN** it answers and names what it could not read
- **WHEN** the Master answers a question that only the human's fact or decision settles
- **THEN** it stays undecided, a refused read or not

### Requirement: A judge round claim is undone and claimed once
A headless role's claim SHALL stamp the reconcile job's judge round beat.
Past its ceiling unanswered, the reconcile job SHALL undo the claim and write it once more; past the next, the Master SHALL leave it to the human.
A miss or an acceptance stop SHALL be recorded as a fact the reconcile job stops the task on; every fact owed SHALL stay until written, oldest first.
#### Scenario: A claim unanswered past its ceiling, a miss or a failed check
- **WHEN** ABC-42's claim a headless role wrote is unanswered past its ceiling **THEN** the reconcile job undoes it and claims once more
- **WHEN** the claim is still unanswered past the next ceiling **THEN** the Master leaves the judge round to the human and the turn is theirs
- **WHEN** no case sends a step at ABC-42's status, and then acceptance fails or lacks an input, before the next tick
- **THEN** both facts are recorded; the reconcile job stops the task on the first and the second stays owed

### Requirement: A deploy in flight is finished, re-run once and stopped by one row
The deploy's recorded steps and each read that listed its pipelines SHALL stamp its beat; a read that listed none SHALL NOT.
Past the ceiling at `REVIEWED` or `APPROVED`, the reconcile job SHALL press `deploy` once more from the recorded steps.
A pipeline red on the code SHALL be recorded, then re-run once by the reconcile job; past the ceiling unread it stops `DEPLOY_UNREAD`.
`StepPolicy` SHALL hold each step's deadline, retries, restarts and ending, one row per `ProgressStep`.
#### Scenario: A press that stopped part way, and a red pipeline
- **WHEN** ABC-42's `deploy` landed one of two repositories and stayed at `REVIEWED` past the ceiling
- **THEN** the reconcile job presses `deploy` once and the press resumes at the second repository
- **WHEN** the pipeline on ABC-42's deploy commit reads red on the code
- **THEN** it is re-run once, recorded before it is sent, and a second red hands the deploy back

### Requirement: A task of parts ends when every part ends
On approval of a plan with a `## Parts` block, `flow/` SHALL open a session per part whose `after` parts ended ([plan](../acceptance-probes/spec.md)).
A part SHALL end when its session hands back; the task SHALL move on as one when every part ended, and no part moves the task alone.
A part started fresh more often than `orchestrator.agent.freshStartCap` SHALL ask the human, naming its id and count; the others go on.
#### Scenario: Parts ending, one past the cap
- **WHEN** `p2` is `after: p1` and `p1` hands back **THEN** `p2`'s session opens; the task reaches `REVIEW_PENDING` once `p2` has handed back too
- **WHEN** `p1` was started fresh eleven times and the cap is `10` **THEN** `p1` asks the human naming `p1` and 11, and `p2` goes on
