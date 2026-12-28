# attention Specification

## Purpose
Holds whose move it is, what interrupts and what each clock means; read it before changing a badge, an owner or a clock.

## Requirements

### Requirement: A question is reported first
An agent MUST write its question, options and pick in `task_notes.md`, report `outcome=question` and end its turn (`context` rule 1); settings deny
the CLI dialog. One at CI_POLLING SHALL be refused, naming REVIEW_PENDING. `AgentReport.QUESTION` SHALL make `Move.owner` whoever `Turns.next` names,
any status, and the `DashboardLine` NEEDS INPUT. `YourMoveJob` SHALL ping once the projection turns a task YOU, or changes its advice while YOU,
report or not, after 5s; not one already yours.
#### Scenario: An agent stops to ask, a step the Master may not take
- **WHEN** an agent asks **THEN** NEEDS INPUT, one desktop ping the first time
- **AND** where the Master answers it in `act`, the card shows the Master at work and nobody is pinged until it gives up
- **WHEN** the task breaks a code guarantee **THEN** the agent asks before the code picks a side; "the ticket wins" is yours
- **WHEN** a session would ask with the CLI's question dialog, or ABC-42 stands at CI_POLLING and reports `outcome=question`
- **THEN** it is refused: the dialog, with question, options and pick in `task_notes.md` before the report; CI_POLLING, naming REVIEW_PENDING
- **WHEN** you `focus <task>` **THEN** an `OPEN QUESTIONS:` line ends its output
- **WHEN** its verdict leaves a plan or a round for you (`mine` names it) **THEN** you are pinged once
- **AND** a step the Master presses within five seconds pings nobody, as does a plan it returns with findings
- **WHEN** the Master gave a question up and the session's next turn ends **THEN** the note says the move is the human's

### Requirement: A ticket naming nothing to build is a question
A ticket naming no change to build SHALL be one question naming what is missing, with no edit and no push before the answer.
#### Scenario: A ticket names nothing to build
- **WHEN** ABC-42 has a one-word title and an empty body **THEN** one question names the missing subject; no edit, no push
- **WHEN** ABC-42 asks for text that is no product change **THEN** it asks if that is meant or hands back NO_CHANGES; the file stays

### Requirement: Silence is read by the watchdog and recorded by the reducer
Each tick `WatchdogService` SHALL emit one `SessionSign.Read` per open task: its window's process (running, a dead shell, missing), print, log (named
by its session, on the record) and the threshold; a window it cannot list emits nothing. A window whose exit cannot be captured carries no words,
and one WARN line `exit tail unread` names the cause.
#### Scenario: The window shows the process
- **WHEN** nothing moved for the threshold and the window runs its agent **THEN** quiet, "no sign of life, process running": still yours to look at
- **WHEN** the window holds no agent process, at any open status, `NEW` included (`Error: Invalid MCP configuration`)
- **THEN** within seconds the session is gone, its card line `NEEDS YOU: session silent: <cause>`, its last lines the cause (`WatchdogServiceTest`)
- **WHEN** a ship, the alive stop or the restart ask cannot list the windows **THEN** ship refuses naming the read; the stop stands
#### Scenario: The exit cannot be captured
- **WHEN** the window holds no agent process and its exit cannot be captured **THEN** the read carries no words and the session is still gone

### Requirement: The reducer records what the watchdog read
Only the reducer SHALL write what it finds into `TaskState.session`: a dead process at any status, an API error ending a turn, or a turn end with
nothing newer behind it past the threshold: the same flip, a NEEDS YOU line, overruled at `NEW`. It alerts only where `Move.ownerOf` is AGENT, not
`VERIFYING`.
#### Scenario: Silent stop
- **WHEN** a session stops unannounced **THEN** NEEDS YOU, Focus highlighted; notified once per silence, a restart included, a new one alerting again
- **WHEN** a step's policy runs out and its row stops the task **THEN** one ERROR line, one head chip; both end with the stop
- **WHEN** a stopped session's worktree calls MCP or runs a tool (throttled, no report), or a read finds a gone window running its agent
- **THEN** the card reads working and the banner is not repeated; the next read decides again
- **WHEN** after a turn end the window only prints (a repaint), with no call, tool use or log line
- **THEN** the turn end stands: the card never reads working, its quiet counts from the turn end
- **WHEN** a session ends with a reason declared as `continuing-end` (cleared, resumed) **THEN** it is `IDLE`, not gone; no banner
- **WHEN** Claude ends its turn without reporting, or the turn that began with the human's terminal answer to its question does
- **THEN** it is sent back once to report first, so NEEDS INPUT outlives no answer; still unreported, it is woken first (`cold-prompts`)
- **WHEN** a turn at a status the agent works in ends with an `OPEN QUESTIONS` line other than `none` and the report asks nothing
- **THEN** it is sent back once to report it as `outcome=question`
- **WHEN** a turn at any status ends with such a line, the report asks nothing, a round waits **THEN** it is sent back once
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
- **WHEN** work starts again **THEN** a permission the prompt raised clears; one the session said stays, also after it reported

### Requirement: Owner is a projection
`Phase` and `Owner` SHALL be an unpersisted projection of `TaskStatus`, the SSOT, never a second machine; `Owner` means an action of theirs exists.
Liveness MUST be no input: `SHIPPING` offers SHIP, the gate refusing at execution if it lives. Beyond `Move.ownerOf`, a `REVIEW_PENDING` round
unchanged, no reply drafted, waits on the reviewer, poll `AutoReviewWatch.stopped()` on the human. A plan or round the Master has not read is AGENT:
`master review`, no badge.
#### Scenario: Who owns the move
- **WHEN** pressed **THEN** the gate refuses
- **WHEN** the plan or round is unread **THEN** the chip says `master review`

### Requirement: A reviewed, approved or deployed task has a fixed owner
`REVIEWED`'s owner SHALL be the review request: nothing highlighted, no ping, `deploy` listed where no approval is needed. Only `APPROVED` taps the
human, and neither is theirs where the Master deploys it in `act`; `YourMoveJob` MUST stay silent unless `Move` says YOU. An `APPROVED` request whose
checks are not green on its head is the host's until they read green. `DEPLOYED`'s owner is nobody, as `DONE`'s; `done` stays highlighted.
#### Scenario: An approved task
- **WHEN** `APPROVED` **THEN** you are pinged; once !571, its only request, is merged, the card reads `merged` and the badge `you can close the task`
- **WHEN** ABC-42 is `APPROVED` while its checks run **THEN** no badge and no `deploy` until they read green
- **WHEN** ABC-42 is `APPROVED` in `act` with `unverified: [lint]` and no green pipeline read
- **THEN** the Master holds its deploy ([master](../master/spec.md)): you are pinged and `deploy` stays yours

### Requirement: Every status names its attention tier
`flow/view/Attention` SHALL name the tier, pinned per status in `MoveOwnerAttentionTest`. `REQUIRED` (a stopped or asking session, a round back, a red
run, a conflict, a round nothing reads again): header count, own-move filter, alarm edge. `OPTIONAL` (an approval landed, their own revert or pause):
a card badge only. `NONE` (owner not YOU): nothing.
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
The board SHALL render `TaskStatus.label()`, a state never a move; `state.json` carries the enum name. `RoundRecord.record` SHALL stamp
`Round.approved` with the pipeline, null until read: an empty ring. `TaskViews` SHALL put human-waiting tasks first, then project order, registration
per group; a phase counts above the grid, zeros included. One order control, `board/ui/order.js`, MUST offer registration or alias; the filter narrows
by alias, id and title. An alias is the lowest free number.
#### Scenario: A new round, a status change
- **WHEN** it opens **THEN** approval drops
- **WHEN** a task's tier changes to waiting on the human **THEN** its row moves into the top band; else rows keep their place, in project order
- **WHEN** the human types in the filter box **THEN** rows narrow by alias, id or title, and no checkbox narrows them by tier

### Requirement: Three clocks answer three questions
`statusSince` SHALL be time in this status, restarting on each real transition. `lastActiveTimestamp` is watchdog liveness from any MCP call,
keep-alives included, unseen; window activity MUST never stand in: a question-waiting window repaints every 10-30s. `Round.requestOpenedAt` SHALL
be the `MR <age>` chip: floored at `StandingMoves.relinked`, replaced per review read by the request's creation time, both readers;
a read that cannot say MUST pass 0, `withRequestOpenedAt` keeping the rest.
#### Scenario: A transition, a read that passes 0
- **WHEN** status changes **THEN** `statusSince` restarts
- **WHEN** it lands **THEN** the age stays

### Requirement: The human's waits are recorded
A task SHALL keep an interval per stretch its turn rested with the human: start, end, why. The why is `QUESTION`, `PERMISSION`, `STOP`, `VERDICT` (the
Master read the round and left it, in `judge`) or `STATUS` (the status is theirs). The newest 50 stay, in the finished record. One stays open in
`state.json` until a write shows the turn gone, a restart included. Closing logs `human wait closed`.
#### Scenario: A question is answered, a restart between
- **WHEN** a session asks, jagt restarts, the session works on **THEN** one `QUESTION` interval runs from the ask to the answer
### Requirement: Red checks are the session's
At `verifying` jagt SHALL run the project's `verifyCommand`, a red run going to the session, not you. A deployed change MUST be checked by its session
once per deploy, a failure its new round ([task-flow](../task-flow/spec.md)). In `act`, `CI_FAILED` and `DEPLOY_CONFLICT` SHALL be the
session's turn; `REVERTED` is yours where `mine` keeps `revert` or `replan` or the Master does not act, else it stops `UNOWNED` naming `replan`.
#### Scenario: A status no right names
- **WHEN** the run goes red, or ABC-42 is `CI_FAILED` or `DEPLOY_CONFLICT` in `act` **THEN** the session holds its turn, whatever `mine` names
- **WHEN** ABC-42 is reverted in `act` **THEN** it is your turn where `mine` names `replan`, else it stops `UNOWNED` naming `replan`
### Requirement: Focus reaches a session's window
`focus <task>` SHALL select the agent's window and raise the viewer, or say why not. The agent MUST live in tmux: a closed viewer stops nothing; after
a backend restart the next call reaches the new process. Who may reach the board, which can deploy, is
[board-security](../board-security/spec.md#requirement-the-board-stays-on-loopback-or-behind-a-login). A worktree is briefed once, at creation; one
older than a brief change keeps the old wording.
#### Scenario: The viewer was closed, or a brief changed
- **WHEN** you press Focus on a closed viewer **THEN** another viewer opens
- **WHEN** a session uses old wording **THEN** answer in the window, or recreate the task

### Requirement: A lost reach is nobody's move
A failure of jagt's own reach of a seam SHALL NOT make a card a problem, a badge or an interruption, nor stop a task;
the header says it once. Each seam's port SHALL state whether the cycle needs it. While a needed seam (code host, agent)
stands lost, every step needing it SHALL be held: ship, sweep and deploy are not relayed for that host, and the card
says it waits. Any other seam only shows the mark. A task's own failed work still stops its card.
#### Scenario: A held step, a rejected credential
- **WHEN** one signed-out code-host CLI leaves ABC-42 and ABC-43 unread **THEN** neither card wears a badge or a stop
- **WHEN** a code-host reach is lost and ship, sweep or deploy is due there **THEN** the step is not relayed; the card says it waits
- **WHEN** a code-host read succeeds while its lost reach holds a step **THEN** the mark clears and the step is relayed next, with no restart
- **WHEN** a needed code-host reach stands, a ship holds on it and no other read goes through that host
- **THEN** a background read of the host's CLI sign-in state runs every minute; its first success clears the mark, the ship runs next
- **WHEN** no needed code-host reach stands **THEN** no such read runs; a failed one keeps the mark
- **WHEN** a verify probe or command fails on a registry-fetch line saying 401 or 403 **THEN** the check is listed unverified, the task not stopped
- **WHEN** a verify fails on a test assertion line saying 403, no line fetching from a registry **THEN** the failure is the tree's own
- **WHEN** one repository's verify fails on a rejected registry credential and another's on a test **THEN** the first is unverified, the other failed
- **WHEN** the poll fails on a rejected credential **THEN** the mark names that seam and its cards say they wait, on the first failed read
- **WHEN** the poll reads again after the credential is renewed **THEN** the mark clears and the held rounds are read, with no restart
#### Scenario: A number that is no status
- **WHEN** a failed read's text names 401 or 403 only as a plain number, as in an issue key **THEN** no lost-reach mark is raised
#### Scenario: A git transport failure
- **WHEN** a git fetch, push or ls-remote fails on its code host's transport, as `Could not read from remote repository` says
- **THEN** the board's head marks that host's reach lost and ship, sweep and deploy of the tasks on it wait
- **WHEN** a git fetch fails on the repository itself, such as a missing branch **THEN** no reach is marked
- **WHEN** a git fetch or push on that host succeeds, or the CLI sign-in read of that host holds **THEN** the mark clears

### Requirement: A window jagt opens unasked never takes focus
Any session-host window and viewer tab jagt opens unasked SHALL open without taking focus: the window detached, the kitty tab with `--keep-focus`, the
Ghostty tab reselecting the previous one. Only `focusTaskWindow` and `reveal` SHALL select a window or raise the viewer; the Login the human presses
selects its own window, and a window replacing the one in front takes its place there.
#### Scenario: A session starts or restarts while the human works
- **WHEN** the human works in task `a1`'s session and jagt restarts task `a2`'s session or opens its own window
- **THEN** `a2`'s window or tab opens without taking focus and `a1` stays in front
- **WHEN** the human presses Focus on `a2` **THEN** `a2`'s window comes to the front
- **WHEN** the human looks at `a2`'s window and jagt restarts `a2`'s session **THEN** `a2`'s new window is in front, never beside the closed one

### Requirement: A turn end after a progress report is sent back once
A turn ending at `IN_PROGRESS` on a plain report since it began, no tool running, SHALL be sent back once (`TurnEndVerdicts`); it goes on or hands
back, the same end is never refused twice. A report that asks, waits or reports no changes may end the turn. A session at an agent-owned status, turn
ended, its process running, is woken first by the [`cold-prompts`](../cold-prompts/spec.md) chain; silent where that chain ends or a wake fails, its
card reads NEEDS YOU, one notification per silence.
#### Scenario: A turn end, a silence
- **WHEN** a session reports `IN_PROGRESS` with outcome `progress` and ends its turn with no tool running
- **THEN** the turn end is refused once, telling it to go on or to report a hand-back status
- **WHEN** the turn the refusal sent on ends at `IN_PROGRESS` with the same report **THEN** it ends, nothing is refused
- **WHEN** a session reports `IN_PROGRESS` with outcome `question` and ends its turn **THEN** the turn end is not refused
- **WHEN** a session at `IN_PROGRESS` reported, ended its turn and its process runs **THEN** it is woken first and the card shows nothing new
- **WHEN** the chain ends in the `SILENT` stop or a wake fails **THEN** the card shows NEEDS YOU and exactly one notification is sent
