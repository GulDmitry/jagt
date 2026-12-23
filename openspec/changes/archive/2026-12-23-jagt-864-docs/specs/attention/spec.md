## MODIFIED Requirements
### Requirement: The board says, never infers
The board SHALL render `TaskStatus.label()`, a state never a move; `state.json` carries the enum name. `RoundRecord.record` SHALL stamp
`Round.approved` with the pipeline, null until read: an empty ring. `TaskViews` SHALL put human-waiting tasks first, then project order, registration
per group; a phase counts above the grid, zeros included. One order control, `board/ui/order.js`, MUST offer registration or alias; the filter narrows
by alias, id and title. An alias is the lowest free number.
#### Scenario: A new round, a status change
- **WHEN** it opens **THEN** approval drops
- **WHEN** a task's tier changes to waiting on the human **THEN** its row moves into the top band; else rows keep their place, in project order
- **WHEN** the human types in the filter box **THEN** rows narrow by alias, id or title, and no checkbox narrows them by tier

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
- **WHEN** the poll fails on a rejected credential **THEN** the mark names that seam and each card it holds says it waits, on the first failed read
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
