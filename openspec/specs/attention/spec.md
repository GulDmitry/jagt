# attention Specification

## Purpose
Holds whose move it is, what interrupts and what each clock means; read it before changing a badge, an owner or a clock.

## Requirements

### Requirement: A question is reported first
An agent MUST write its question, options and pick in `task_notes.md`, report `outcome=question` and end its turn (rule 1 of the brief's `context`
step); its settings deny the CLI's question dialog. A question reported at CI_POLLING SHALL be refused, naming REVIEW_PENDING.
#### Scenario: An agent stops to ask
- **WHEN** an agent asks
- **THEN** NEEDS INPUT, one desktop ping the first time
- **AND** where the Master answers it in `act`, the card shows the Master at work and nobody is pinged until it gives up
- **WHEN** the task breaks a code guarantee
- **THEN** the agent asks before the code picks a side; "the ticket wins" is yours
- **WHEN** a session would ask with the CLI's question dialog, or ABC-42 stands at CI_POLLING and reports `outcome=question`
- **THEN** it is refused: the dialog, with question, options and pick in `task_notes.md` before the report; CI_POLLING, naming REVIEW_PENDING
- **WHEN** you `focus <task>`
- **THEN** an `OPEN QUESTIONS:` line ends its output

### Requirement: A question pings whoever's move it is
`AgentReport.QUESTION` SHALL make `Move.owner` whoever `Turns.next` names, from any status, and the `DashboardLine` NEEDS INPUT. `YourMoveJob` SHALL
ping once the projection turns a task YOU, or changes its advice while YOU, a report or not, after five seconds; not one already yours at start.
#### Scenario: A step the Master may not take
- **WHEN** its verdict leaves a plan or a round for you (`mine` names it)
- **THEN** you are pinged once; a step the Master presses within five seconds pings nobody

### Requirement: Silence is read by the watchdog and recorded by the reducer
Each tick `WatchdogService` SHALL emit one `SessionSign.Read` per open task: its window's process (running, a dead shell, missing), print, log (named
by its session, on the record) and the threshold; a window it cannot list emits nothing.
#### Scenario: The window shows the process
- **WHEN** nothing moved for the threshold and the window runs its agent
- **THEN** quiet, "no sign of life, process running": still yours to look at
- **WHEN** the window holds no agent process, at any open status, `NEW` included (`Error: Invalid MCP configuration`)
- **THEN** within seconds the session is gone, its card line `NEEDS YOU: session silent: <cause>`, its last lines the cause (`WatchdogServiceTest`)
- **WHEN** a ship, the session-alive stop or the restart ask cannot list the windows
- **THEN** ship refuses naming the read, the stop stands, nothing is asked

### Requirement: The reducer records what the watchdog read
Only the reducer SHALL write what it finds into `TaskState.session`: a dead process at any status, an API error ending a turn, or a turn end with
nothing newer behind it past the threshold: the same flip, a NEEDS YOU line, overruled at `NEW`. It alerts only where `Move.ownerOf` is AGENT, not
`VERIFYING`.
#### Scenario: Silent stop
- **WHEN** a session stops unannounced
- **THEN** NEEDS YOU, Focus highlighted; logged and notified once per silence, a restart included, a new one alerting again
- **WHEN** a stopped session's worktree calls MCP or runs a tool (throttled, no report), or a read finds a gone window running its agent
- **THEN** the card reads working and the banner is not repeated; the next read decides again
- **WHEN** after a turn end the window only prints (a repaint), with no call, tool use or log line
- **THEN** the turn end stands: the card never reads working, its quiet counts from the turn end
- **WHEN** a session ends with a reason declared as `continuing-end` (cleared, resumed)
- **THEN** it is recorded as `IDLE`, not as gone; no banner is sent
- **WHEN** Claude ends its turn without reporting, or the turn that began with the human's terminal answer to its question does
- **THEN** it is sent back once to report first, so NEEDS INPUT outlives no answer; still unreported, it is woken first (`cold-prompts`)
- **WHEN** a turn at a status the agent works in ends with an `OPEN QUESTIONS` line other than `none` and the report asks nothing
- **THEN** it is sent back once to report it as `outcome=question`
- **WHEN** a turn at any status ends with such a line, the report asks nothing and the task holds an untaken review round
- **THEN** it is sent back once the same way
- **WHEN** the CLI ends a turn on an API error and names `overloaded`
- **THEN** NEEDS YOU at once with no threshold, saying its turn failed: overloaded, the CLI's own error word
- **WHEN** any report arrives **THEN** the stop clears

### Requirement: A blocked prompt comes from the runtime's typed event
A blocked prompt MUST come from the runtime's typed `permission-request` event, never from wording: a Notification is always `idle`. The report is
answered with nothing, so the CLI shows its own dialog. The stop SHALL be the reducer's alone, on the transition only, cleared by any report
(`withStatus`), a later alive sign winning by arrival.
#### Scenario: A permission prompt
- **WHEN** a session sits at one and its report is plain
- **THEN** within seconds NEEDS INPUT, answer the session, no stopped banner, no key sent; a plain turn end is silent until nothing moved for a while
- **WHEN** it is the runtime's `trust-dialog` at `NEW`, jagt reads the window alone
- **THEN** the human gets one desktop notification naming its cause, not one per tick
- **WHEN** work starts again
- **THEN** a permission the prompt raised clears; one the session said stays, also after it reported

### Requirement: Owner is a projection
`Phase` and `Owner` SHALL be an unpersisted projection of `TaskStatus`, the SSOT, never a second state machine. `Owner` means an action of theirs
exists. Liveness MUST be no input: `SHIPPING` is offered SHIP, the gate refusing at execution if the agent is alive.
#### Scenario: Who owns the move
- **WHEN** pressed **THEN** the gate refuses

### Requirement: A review round or an unread plan waits on the agent or the reviewer
Beyond `Move.ownerOf`, a `REVIEW_PENDING` round changing nothing and drafting no reply SHALL wait on the reviewer, one whose poll
`AutoReviewWatch.stopped()` on the human. A plan or round the Master has not read (`RoundState.arbiterReading`,
`StandInStatuses.readByTheArbiter`) SHALL be
AGENT: `master review`, no badge.
#### Scenario: An unread plan or round
- **WHEN** the plan or round is unread
- **THEN** the chip says `master review`

### Requirement: A reviewed, approved or deployed task has a fixed owner
`REVIEWED`'s owner SHALL be the review request: nothing highlighted, no ping, `deploy` listed where no approval is needed. Only `APPROVED` taps the
human, and neither is theirs where the Master deploys it in `act`; `YourMoveJob` MUST stay silent unless `Move` says YOU. An `APPROVED` request
whose checks are not green on its head is the host's until they read green. `DEPLOYED`'s owner is nobody, as `DONE`'s; `done` stays highlighted.
#### Scenario: An approved task
- **WHEN** `APPROVED`
- **THEN** you are pinged; once !571, its only request, is merged, the card reads `merged` and the badge `you can close the task`
- **WHEN** ABC-42 is `APPROVED` while its checks run
- **THEN** no badge and no `deploy` until they read green
- **WHEN** ABC-42 is `APPROVED` in `act` with `unverified: [lint]` and no green pipeline read
- **THEN** the Master holds its deploy ([master](../master/spec.md)): you are pinged and `deploy` stays yours

### Requirement: Every status names its attention tier
`flow/view/Attention` SHALL name the tier, pinned per status in `MoveOwnerAttentionTest`. `REQUIRED` (a stopped or asking session, a round back, a red
run, a conflict,
a round nothing reads again): header count, own-move filter, alarm edge. `OPTIONAL` (an approval landed, their own revert or pause):
a card badge only. `NONE`
(owner not YOU): nothing.
#### Scenario: Owner not YOU
- **WHEN** `NONE` **THEN** nothing shows

### Requirement: The badge names the act
The badge MUST name the act, never the tier (`Move.ask`): the highlighted verb, or the card where the act is reading; `Move.hint` SHALL say it at
sentence length as tooltip. The quiet tier speaks in grammar, not colour: an imperative against an offer.
#### Scenario: A move that can wait
- **WHEN** `OPTIONAL` **THEN** the badge offers

### Requirement: A question outranks its status
A question back with its round SHALL badge `review the round`, hint `focus`, at `REVIEW_PENDING`; elsewhere `answer the session` is the move;
`Move.primaryOf` stays FOCUS. At `REVIEW_PENDING` still WATCHING it MUST be `OPTIONAL`: no count, filter or alarm colour, `NEEDS` losing its red; a
`PROBLEM` line does not. A closed task's leftover message cannot flip one.
#### Scenario: A question while watching
- **WHEN** asked at `REVIEW_PENDING` WATCHING **THEN** `NEEDS` is not red

### Requirement: The board says, never infers
The board SHALL render `TaskStatus.label()` (`out for review`, `not shipped`, `awaiting approval`), a state, never a move; the enum name is the wire
value `state.json` carries. `RoundRecord.record` SHALL stamp `Round.approved` with the pipeline, null until read: an empty ring beside the
request until it lands.
#### Scenario: A new round
- **WHEN** it opens **THEN** approval drops

### Requirement: The board orders its tasks
`TaskViews` SHALL put the tasks waiting on the human first, then the rest in project order, each group in registration order. A phase is a count
above the grid, zeros included. One order control, `board/ui/order.js`, MUST offer registration or alias; all else narrows: a filter over alias, id
and title, typed in the filter box alone. An alias is the lowest free number, so alias order puts a new task where a retired one sat.
#### Scenario: A status changes
- **WHEN** a task's tier changes to waiting on the human
- **THEN** its row moves into the band on top; where no tier changes, rows keep their place, in project order
- **WHEN** the human types in the filter box
- **THEN** rows narrow by alias, id or title, and no checkbox narrows them by tier

### Requirement: Three clocks answer three questions
`statusSince` SHALL be time in this status, restarting on every real transition. `lastActiveTimestamp` is watchdog liveness from any MCP call,
keep-alives included, shown nowhere; window activity MUST never stand in: a window waiting on a question repaints every 10-30s, so nothing is
stamped.
#### Scenario: A transition
- **WHEN** status changes **THEN** `statusSince` restarts

### Requirement: The MR chip counts from the request's opening
`TaskState.requestOpenedAt` SHALL be the `MR <age>` chip: a floor at `TaskState.relinked`, replaced on each review read by the request's creation
time (`ReviewFacts.openedAt`, both readers); a read that cannot say MUST pass 0, `withRequestOpenedAt` keeping what is there.
#### Scenario: A read passes 0
- **WHEN** it lands **THEN** the age stays

### Requirement: The human's waits are recorded
A task SHALL keep an interval per stretch its turn rested with the human: start, end, why. The why is `QUESTION`, `PERMISSION`, `STOP`, `VERDICT`
(the Master read the round and left it, in `judge`) or `STATUS` (the status is theirs). The newest 50 stay, in the finished record. One stays open in
`state.json` until a write shows the turn gone, a restart included. Closing logs `human wait closed`.
#### Scenario: A question is answered, a restart between
- **WHEN** a session asks, jagt restarts, the session works on
- **THEN** one `QUESTION` interval runs from the ask to the answer

### Requirement: Red checks are the session's
At `verifying` jagt SHALL run the project's `verifyCommand`, a red run going to the session, not you. A deployed change MUST be checked by its
session once per deploy, a failure its new round ([task-flow](../task-flow/spec.md)).
#### Scenario: A red verification
- **WHEN** the run goes red **THEN** the session gets it

### Requirement: Focus reaches a session's window
`focus <task>` SHALL select the agent's window and raise the viewer, or say why not. The agent MUST live in tmux: a closed viewer stops nothing;
after a backend restart the next call reaches the new process. Who may reach the board, which can deploy, is
[board-security](../board-security/spec.md#requirement-the-board-stays-on-loopback-or-behind-a-login).
A worktree is briefed once, at creation; one older than a brief change keeps the old wording.
#### Scenario: The viewer was closed, or a brief changed
- **WHEN** you press Focus on a closed viewer **THEN** another viewer opens
- **WHEN** a session uses old wording
- **THEN** answer in the window, or recreate the task

### Requirement: A lost reach is nobody's move
A failure of jagt's own reach of a code host SHALL NOT make a card a problem, a badge or an interruption. It SHALL NOT stop a task; the header says
it once. A failure of a task's own work still stops its card.
#### Scenario: Two deploys, one signed-out CLI
- **WHEN** one signed-out code-host CLI leaves ABC-42 and ABC-43 unread
- **THEN** neither card wears a badge or a stop

### Requirement: A window jagt opens unasked never takes focus
Any session-host window and viewer tab jagt opens unasked SHALL open without taking focus: the window detached, the kitty tab with
`--keep-focus`, the Ghostty tab reselecting the previous one. Only `focusTaskWindow` and `reveal` SHALL select a window or raise the
viewer; the Login the human presses selects its own window, and a window replacing the one in front takes its place there.
#### Scenario: A session starts while the human works in another
- **WHEN** the human works in task `a1`'s session and jagt restarts task `a2`'s session or opens its own window
- **THEN** `a2`'s window or tab opens without taking focus and `a1` stays in front
- **WHEN** the human presses Focus on `a2`
- **THEN** `a2`'s window comes to the front
#### Scenario: A session restarts while the human looks at it
- **WHEN** the human looks at task `a2`'s window and jagt restarts `a2`'s session
- **THEN** `a2`'s new window is in front, never a neighbour of the closed one

### Requirement: A turn end after a progress report is sent back once
A turn that ends at `IN_PROGRESS` with a plain report made since the turn began and no tool running SHALL be sent back once
(`TurnEndVerdicts`) to go on or to report a hand-back status. A turn the refusal sent on ends: the same turn end is never refused twice in a row.
A report that asks, waits or reports no changes is a report the turn may end on.

#### Scenario: A progress report and a turn end
- **WHEN** a session reports `IN_PROGRESS` with outcome `progress` and ends its turn with no tool running
- **THEN** the turn end is refused once, telling it to go on or to report a hand-back status

#### Scenario: The refusal sent the turn on
- **WHEN** the turn the refusal sent on ends at `IN_PROGRESS` with the same report
- **THEN** it ends, nothing is refused

#### Scenario: A report that asks
- **WHEN** a session reports `IN_PROGRESS` with outcome `question` and ends its turn
- **THEN** the turn end is not refused

### Requirement: A session silent after its own report is the human's
A session at an agent-owned status whose turn ended after its own report, and which stays silent past `watchdog.staleAfter`, SHALL be
silent, not wakeable: its card reads NEEDS YOU and one notification is sent per silence (`SessionPhase`, `SilenceAlert`, `PointCatalogue`).
A session whose turn ended with no report stays wakeable first.

#### Scenario: Silence after a progress report
- **WHEN** a session at `IN_PROGRESS` reported, ended its turn and nothing moved past `watchdog.staleAfter`
- **THEN** the card shows NEEDS YOU and exactly one notification is sent

#### Scenario: Silence after a turn with no report
- **WHEN** a session at `IN_PROGRESS` ended its turn with no report and its process runs
- **THEN** it is woken first and the human is told only where the wake fails
