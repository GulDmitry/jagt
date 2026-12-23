# board Specification

## Purpose
Holds what a card shows and the surface it is drawn on; read it before changing how the board draws a task or a mark.

## Requirements

### Requirement: The board is the one surface over one projection
The board, an app of its own in `board/`, SHALL be the one front-end. Its projection is `flow/Move` + `flow/view/TaskView`, built by
`service/task/TaskViews`, rendered by `/api/tasks`; gate and button read one `FlowRules.allows`; `TaskViews.snapshot()` reads the
configuration once a render. A second surface MUST add no second answer to a board question. Stopping the backend is no verb.
#### Scenario: Ship
- **WHEN** `ship` runs; **THEN** it asks its button's `FlowRules`

### Requirement: A mark says what it replaces
The colour legend SHALL be a section of the `help` report (`board/ui/legend.js`), never a control beside it; colours are
[design.md](../../../docs/rules/design.md)'s. A control the board lacks is the bug: New task form's branch-strategy picker and MCP schema both read
`task/repo/BranchStrategy`. A verb with all its inputs gets no form. The project key shows only where projects are several, in the install or task.
#### Scenario: A mark is unclear, the launch row
- **WHEN** the human opens `Help`; **THEN** above the commands every mark stands beside its one board-wide meaning
- **WHEN** the human presses New task or `t`
- **THEN** a dialog offers ticket, a box per project, base branch, `plan first / project unknown`, notes, branch strategy, Start
#### Scenario: A project is hovered in the launch row, Start with no project
- **WHEN** the human hovers a project's name or box; **THEN** its hover shows the whole `jagt.yml` entry and the remote's address
- **WHEN** the human presses Start with no box ticked and `plan first / project unknown` unticked
- **THEN** the form says "Choose a project, or start with plan first" and sends nothing
- **AND** it says the server's other refusals itself: spaces in the ticket, no ticket and no notes, notes alone and no project of several
- **WHEN** `plan first / project unknown` is ticked; **THEN** Start sends the task with no project, and no router is asked
#### Scenario: Resuming a request
- **WHEN** the human resumes a review request; **THEN** `resume <url>` after ⌘K is the one control

### Requirement: The board is pushed to, never polls, and acts on data
The board SHALL NOT poll: `TaskEventStream` forwards `StateWritten` as payload-free SSE at
`/api/events`, and a role's new log line as `role-log` naming the role, beside a 20s beat. Each connect reads the board once.
A card carries `data-action`, never a closure, so a rebuilt card cannot act for its old task.
#### Scenario: The backend goes away
- **WHEN** the push connection drops, or misses two beats; **THEN** the board dims and says `backend unreachable` until it reconnects
- **AND** every control that writes to the backend is inert; the filter, theme and language, local to the browser, still answer
- **AND** the installed board's app icon shows the header's count, 2 when two tasks wait, and no badge at 0 or an unreachable backend
- **WHEN** the browser lacks `navigator.setAppBadge`; **THEN** the board renders as before and nothing throws

### Requirement: A banner leads to its task
A desktop banner SHALL click through to its task (`UserNotifier.notify(…, link)`), macOS-only: no caller may depend on it.
#### Scenario: Clicking a notification
- **WHEN** the human clicks one; **THEN** the board opens filtered to that task; elsewhere the title names the task
- **WHEN** `ABC-42`, shown on its card as `p3`, stops
- **THEN** the banner reads `jagt · p3 · ABC-42 · agent stopped`; a task without a short name reads `jagt · ABC-42 · agent stopped`

### Requirement: Facts sit on the thing they are about
The task number SHALL open the ticket. Where the board names projects, each project's name opens its own request, and once one
has a request, only those with one are named; on a board of one project the `request` chip does. The chip shows the request's own
age, green with ✓ once approved. Its hover says how often the task shipped, from the second ship on. The Deploy button is green
while the work is live. A `⚐` beside the title flags the task, in this browser alone.
#### Scenario: Taking the colour off, a card on a board of several projects
- **WHEN** a live task is reverted; **THEN** the Deploy button loses its green
- **WHEN** ABC-42 in `alpha`, its request open 8h, shares the board with a task in `beta`
- **THEN** its card reads `alpha 8h`, the name opening the request, and no `request` word
#### Scenario: A task shipped again, a repository with no request beside one with a request
- **WHEN** ABC-42 shipped twice; **THEN** its request chip's hover reads `shipped 2 times`
- **WHEN** ABC-42 works in `alpha` and `beta`, and only `beta` has a request; **THEN** its card names `beta` alone, the name opening the request

### Requirement: A mark naming an action opens it
The mark of a task waiting for its plan (`read the plan`) SHALL be a keyboard-reachable button opening that plan in the Artifacts tab.
#### Scenario: Clicking the plan mark
- **WHEN** ABC-42 waits for its plan and its mark is clicked; **THEN** the Artifacts tab opens on `plan.md`

### Requirement: A plan shows what changed since its last approval
Each `approve-plan` SHALL keep the approved `plan.md` as the task's baseline, in jagt's own root, not the worktree.
The Artifacts tab SHALL render `plan.md` against that baseline: a line new or changed is bold with a bar,
a removed line struck through in the muted colour where it stood. No approved plan, no marks. No other document is marked.
#### Scenario: No plan approved yet
- **WHEN** ABC-42's plan is open in the Artifacts tab and no `approve-plan` ran; **THEN** no line is marked and none is struck
#### Scenario: Changed after the approval
- **WHEN** ABC-42's plan was approved, then a line was rewritten and another deleted
- **THEN** the rewritten line is marked, the deleted one is shown struck through, and every other line is plain
#### Scenario: Approved again
- **WHEN** the changed plan is approved; **THEN** it becomes the baseline and the next read of the plan marks nothing

### Requirement: Only news is on screen
The line under a card SHALL carry news only: NEEDS INPUT, ANSWERED, PROBLEM, NEEDS YOU. The next poll or job run sits
in a tooltip; a stopped poll, failed job or stopped `act` gets its own mark. A status says itself in words; the
highlighted button says what to do. A badge is the human's move; a quiet "you can …" can wait.
#### Scenario: A deployed task
- **WHEN** a task is deployed; **THEN** it wears no badge: `done` is its only move
- **AND** while no job's last run failed, no jobs chip shows; once one threw, its hover names it and its cause until its next clean run

### Requirement: Components ship as the files that run
The board SHALL render Preact components written with `htm`, served from `board/vendor/` byte for byte as the npm registry published them.
The page's import map resolves them. A page SHALL load nothing from outside the jar. The board's code and styles SHALL weigh under 252 KB,
the style book not counted (`BoardAssetsTest`). A manifest and two PNG icons from the jar make it installable from the URL the banner prints.
#### Scenario: A shipped file is not what ships
- **WHEN** `vendor/preact.mjs` differs from the published 11.2.0 by one byte; **THEN** `BoardAssetsTest` fails naming the file
- **WHEN** a page under `board/` loads a script or a stylesheet from `https://` **THEN** `BoardAssetsTest` fails
- **WHEN** a human installs the board from Chrome or Safari
- **THEN** it opens in its own window at `/`, and `GET /manifest.webmanifest` answers `application/manifest+json`

### Requirement: The styleguide draws every state
`styleguide.html` SHALL render in both themes each component in each state its `styleguide/` fixtures name: a card per status
and stop trigger the backend sends, and the legend. A component reads no module state and no `ui/` module: its props carry all it shows.
#### Scenario: Opening the styleguide
- **WHEN** a human opens `/styleguide.html`; **THEN** each card state, status and stop trigger stands as a named card in both themes; nothing throws

### Requirement: A press is logged as a control and a status
The board SHALL log each press as `{at, control, status}` to `interactions.jsonl` beside `state.json`, unless `interactionLog: false`. `control`
names the verb, report or element; `status` is the task's status or null. A press SHALL NOT carry a task id, an alias, a ticket or typed text. A
batch is sent two seconds after a burst begins, holds at most 50 presses, and is refused whole when one press breaks the shape.
#### Scenario: Pressing Focus, a press refused or switched off
- **WHEN** the human presses Focus on an agent's working task; **THEN** a line holds `action:focus` and `IN_PROGRESS`, and nothing naming the task
- **WHEN** a batch carries a control with a space, a status in lower case, or a date a day away
- **THEN** it is refused with a sentence, and nothing of it is written
- **WHEN** `interactionLog: false`; **THEN** a batch is checked and nothing is written

### Requirement: The press log notes two sightings
The board SHALL log `shown:required` when a task's attention BECOMES required, and `shown:jobs-failed` when the failed-jobs chip appears. Both SHALL
go through a press's batch and switch. A sighting is logged once per change, never per render, and the first board painted only seeds.
`shown:required` carries the task's status and `shown:jobs-failed` null; neither carries a task id or text.
#### Scenario: A sighting
- **WHEN** a task's attention turns REQUIRED, or the hidden failed-jobs chip appears, on a board already painted
- **THEN** one line holds `shown:required` and its status, or `shown:jobs-failed` and null; further renders add none

### Requirement: A lost reach shows in the board's head
Where jagt cannot reach a seam, the header SHALL show ONE mark; a read failing on an expired, revoked or rejected
credential raises it. It names driver and host, or counts them; its hover lists each row's project, seam, host,
cause, fix and next probe time. It replaces the per-card `DEPLOY_UNREAD` stop on that cause and wears the broken
colour. `login` SHALL open the driver's login as a Session tab window's process, never a keystroke. The mark
stands until a read through that seam succeeds.
#### Scenario: A rejected credential, several lost reaches, one mark
- **WHEN** the code host's CLI is signed out of `git.example.invalid` while ABC-42 and ABC-43 are deployed
- **THEN** no card stops; the header says the CLI is not logged in there, its hover the driver's login command
- **WHEN** a code-host read fails on an expired token **THEN** the head shows the mark naming driver and host, and no card stops
- **WHEN** a read through an optional seam (error tracker, notification channel, tracker intake) fails on one
- **THEN** the mark shows with its row optional, and every task's work goes on
- **WHEN** a seam rejects a credential jagt read from an environment variable
- **THEN** the hover names the variable and says jagt reads it at start, so a restart applies the renewed value
- **WHEN** the next read through that seam succeeds **THEN** the mark clears and every held step runs, with no restart
- **WHEN** three reaches are lost in two projects, two seams; **THEN** one mark counts 3, its hover listing each row's project, seam, host, cause, fix
- **WHEN** one of them reads green **THEN** only that row leaves and the count is 2
- **WHEN** two projects lose the same seam on the same host and one turns green; **THEN** both stood as two rows, and only that project's row leaves
- **WHEN** the Master reads the lost reaches **THEN** it gets the rows the hover lists plus the tasks each holds
#### Scenario: The human presses the mark, an MCP server or the release feed is down
- **WHEN** the human signs in through the mark **THEN** the next deploy read through that CLI on that host clears it, no restart
- **WHEN** the CLI is not installed **THEN** the mark names it and is not pressable
- **WHEN** the human presses the mark **THEN** the dialog shows the full error as selectable text, a copy of it pastes the same text
- **AND** the dialog stays while the pointer moves
- **WHEN** a failed read finds an MCP server down **THEN** the mark opens `claude` as the Session tab's login window, `say` types `/mcp`
- **AND** a minutely read finding all connected clears the mark
- **WHEN** a release check cannot read the feed **THEN** the head mark names its driver and host, and the next good read clears it
- **WHEN** a read starts while an account's MCP connector is still connecting **THEN** the read waits for it, and the header shows no mark
#### Scenario: An unused MCP server is not a lost reach
- **WHEN** a seam names its MCP server and the CLI lists others needing a login; **THEN** the header shows no mark
- **WHEN** the server a seam names needs a login; **THEN** the mark names the seam and the server, and that seam's work is held
- **WHEN** no seam names a server and a read fails; **THEN** the read shows its server and cause, and the header shows no mark

### Requirement: A login jagt opens shows its code whole
A login jagt opens SHALL open no browser: the board shows the login's one-time code and device URL whole.
Where the driver's CLI offers no device flow, its own login prompt shows on the Session tab, and `say` answers it.
#### Scenario: A login with or without a device flow
- **WHEN** a code host's CLI offers a device flow and its login starts
- **THEN** the board shows the one-time code and the device URL whole, and jagt opens no browser
- **WHEN** a code host's CLI offers no device flow **THEN** its own login prompt shows on the Session tab, and `say` answers it

### Requirement: Every enabled model role's log opens in the board's pane
Each model role that runs SHALL have one chip in the head, named by its id: the Master, acceptance, triage, the code reviewer and any added later.
Each has one feed, an in-memory logback appender `ROLE_<id>` on its module's classes, read at `/api/roles/<id>/log`, announced by `role-log`.
A disabled role, or one a human holds, has no chip. jagt opens no tmux window for a role.
#### Scenario: A role's log
- **WHEN** the human presses the Master's chip; **THEN** its log stands in the pane, newest entry on top, and follows new entries
- **WHEN** the human presses the chip of the open log; **THEN** the pane hides it and the Master keeps working
- **WHEN** a role's log stands; **THEN** the pane's back row reads `‹ all tasks · <role> log`
#### Scenario: An empty log on an empty board
- **WHEN** the human opens the Master's log on a board with no tasks and nothing logged
- **THEN** the empty line stands, in the log's style, where the newest entry would; no task filter, count, key hint, `No tasks yet` or phase bar shows
- **WHEN** the Master logs its first entry; **THEN** it replaces the empty line at the top
#### Scenario: A role that does not run
- **WHEN** a role is disabled, or a human holds it; **THEN** the head shows no chip for it
#### Scenario: The code reviewer's chip
- **WHEN** `roles/code-reviewer` is installed and `roles.code-reviewer.enabled` is not `false`; **THEN** the head shows the chip `code-reviewer`
- **WHEN** the human presses it; **THEN** the code reviewer's log stands in the pane, as the Master's does
- **WHEN** `roles.code-reviewer.enabled` is `false`; **THEN** the head shows no chip for it

### Requirement: A red role chip's detail is read as text
Pressing a red role chip SHALL open its detail as selectable text in the report dialog.
#### Scenario: A start cut short is copied
- **WHEN** the human presses `start interrupted`; **THEN** the dialog's text copies whole and stays while the pointer moves

### Requirement: Every log view lists newest first
The Master's and every role's log, the session log and the `tail` report SHALL render through one `LogLines` component.
One block per entry, newest on top, a 6px gap; time (`HH:MM:SS` UTC) and INFO level `--muted`, WARN and ERROR `--danger`, message `--text`.
The legend has a row for the muted time and one for a danger entry. The session tab's `.screen` stays in terminal order.
#### Scenario: A log
- **WHEN** a human opens the Master's log with a refusal, a move and a note; **THEN** newest on top, a gap between, refusal `--danger`, times muted
- **WHEN** entries arrive while the human has scrolled down; **THEN** the entries being read stay in view
- **WHEN** a press on ABC-42 (`p3`) answers; **THEN** its toast and log row link `p3 ABC-42` to it in a new tab; a global command's row has none

### Requirement: Three timers remain
Three timers SHALL remain, counted by `board-timers`. `ui/controls.js` repaints every 15s, for the ACTIVE clock. `ui/tabs.js` re-reads the
peek and the Session tab's window list every 5s. `ui/followup.js` repaints an open report every 3s, for 5 minutes at most after a typed line.
#### Scenario: A typed line gets no answer
- **WHEN** a line typed at an open report gets no answer within 5 minutes
- **THEN** the board stops repainting and a toast says the session is silent
