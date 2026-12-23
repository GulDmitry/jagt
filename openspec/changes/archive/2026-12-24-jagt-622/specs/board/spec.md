## MODIFIED Requirements
### Requirement: The board is pushed to, never polls, and acts on data
The board SHALL NOT poll: `TaskEventStream` forwards `StateWritten` as payload-free SSE at
`/api/events`, and a role's new log line as `role-log` naming the role, beside a 20s beat. Each connect reads the board once.
A card carries `data-action`, never a closure, so a rebuilt card cannot act for its old task.
#### Scenario: The backend goes away
- **WHEN** the push connection drops, or misses two beats; **THEN** the board dims and says `backend unreachable` until it reconnects
- **AND** every control that writes to the backend is inert; the filter, theme and language, local to the browser, still answer
- **AND** the installed board's app icon shows the header's count, 2 when two tasks wait, and no badge at 0 or an unreachable backend
- **WHEN** the browser lacks `navigator.setAppBadge`; **THEN** the board renders as before and nothing throws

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
