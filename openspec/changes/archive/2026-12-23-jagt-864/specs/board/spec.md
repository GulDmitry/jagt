## MODIFIED Requirements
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
- **WHEN** three reaches stand lost in two projects and two seams
- **THEN** one mark with count 3, its hover listing each row's project, seam, host, cause and fix
- **WHEN** one of them reads green **THEN** only that row leaves and the count is 2
- **WHEN** two projects lose the same seam on the same host and one project's read turns green
- **THEN** both stood as two rows, and only that project's row leaves
- **WHEN** the Master reads the lost reaches **THEN** it gets the rows the hover lists plus the tasks each holds
#### Scenario: The human presses the mark, an MCP server or the release feed is down
- **WHEN** the human signs in through the mark **THEN** the next deploy read through that CLI on that host clears it, no restart
- **WHEN** the CLI is not installed **THEN** the mark names it and is not pressable
- **WHEN** the human presses the mark
- **THEN** the dialog shows the full error as selectable text, a copy of it pastes the same text
- **AND** the dialog stays while the pointer moves
- **WHEN** a failed read finds an MCP server down
- **THEN** the mark opens `claude` as the Session tab's login window, `say` types `/mcp`
- **AND** a minutely read finding all connected clears the mark
- **WHEN** a release check cannot read the feed **THEN** the head mark names its driver and host, and the next good read clears it
- **WHEN** a read starts while an account's MCP connector is still connecting **THEN** the read waits for it, and the header shows no mark
#### Scenario: An unused MCP server is not a lost reach
- **WHEN** a seam names its MCP server and the CLI lists others needing a login; **THEN** the header shows no mark
- **WHEN** the server a seam names needs a login; **THEN** the mark names the seam and the server, and that seam's work is held
- **WHEN** no seam names a server and a read fails; **THEN** the read shows its server and cause, and the header shows no mark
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
### Requirement: A press is logged as a control and a status
The board SHALL log each press as `{at, control, status}` to `interactions.jsonl` beside `state.json`, unless `interactionLog: false`. `control`
names the verb, report or element; `status` is the task's status or null. A press SHALL NOT carry a task id, an alias, a ticket or typed text. A
batch is sent two seconds after a burst begins, holds at most 50 presses, and is refused whole when one press breaks the shape.
#### Scenario: Pressing Focus, a press refused or switched off
- **WHEN** the human presses Focus on an agent's working task; **THEN** a line holds `action:focus` and `IN_PROGRESS`, and nothing naming the task
- **WHEN** a batch carries a control with a space, a status in lower case, or a date a day away
- **THEN** it is refused with a sentence, and nothing of it is written
- **WHEN** `interactionLog: false`; **THEN** a batch is checked and nothing is written
