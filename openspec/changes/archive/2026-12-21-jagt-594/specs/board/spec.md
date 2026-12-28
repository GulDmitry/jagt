## MODIFIED Requirements

### Requirement: A lost reach shows in the board's head
Where jagt cannot reach a seam, the header SHALL show ONE mark; a read failing on an expired, revoked or rejected
credential raises it. It names driver and host, or counts them; its hover lists each row's project, seam, host,
cause, fix and next probe time. It replaces the per-card `DEPLOY_UNREAD` stop on that cause and wears the broken
colour. `login` SHALL open the driver's login as a Session tab window's process, never a keystroke. The mark
stands until a read through that seam succeeds.
#### Scenario: The code host's CLI is signed out
- **WHEN** the code host's CLI is signed out of `git.example.invalid` while ABC-42 and ABC-43 are deployed
- **THEN** no card stops; the header says the CLI is not logged in there, its hover the driver's login command
#### Scenario: A code host rejects an expired token
- **WHEN** a code-host read fails on an expired token
- **THEN** the head shows the mark naming driver and host, and no card stops
#### Scenario: An optional seam rejects an expired token
- **WHEN** a read through an optional seam, such as the error tracker, a notification channel or tracker intake, fails on an expired token
- **THEN** the head mark shows with its row optional, and every task's work goes on
#### Scenario: The next read succeeds
- **WHEN** the next read through that seam succeeds
- **THEN** the mark clears and every held step runs, with no restart
#### Scenario: Three lost reaches make one mark
- **WHEN** three reaches stand lost in two projects and two seams
- **THEN** the head shows one mark with count 3, its hover listing each row's project, seam, host, cause and fix
#### Scenario: One row reads green
- **WHEN** one of the three reads green
- **THEN** only that row leaves the hover and the count is 2
#### Scenario: Two projects lose one seam on one host
- **WHEN** two projects lose the same seam on the same host and one project's read of it turns green
- **THEN** both stood as two rows, and only that project's row leaves
#### Scenario: The Master reads the lost reaches
- **WHEN** the Master reads the lost reaches
- **THEN** it gets the rows the hover lists plus the tasks each holds
#### Scenario: A credential from an environment variable
- **WHEN** a seam rejects a credential jagt read from an environment variable
- **THEN** the hover names the variable and says jagt reads it at start, so a restart applies the renewed value
#### Scenario: The human logs in
- **WHEN** the human presses the mark and signs in; **THEN** the next deploy read through that CLI on that host clears the mark, with no restart
#### Scenario: No command can fix it
- **WHEN** the CLI is not installed; **THEN** the mark names it and is not pressable
#### Scenario: An error is copied from its mark
- **WHEN** the human presses the mark
- **THEN** the dialog shows the full error as selectable text, a copy of it pastes the same text,
  and it stays while the pointer moves
#### Scenario: The assistant's MCP server needs a login
- **WHEN** a failed read finds an MCP server down
- **THEN** the mark opens `claude` as the Session tab's login window, `say` types `/mcp`; a minutely read finding all connected clears it
#### Scenario: The release feed cannot be read
- **WHEN** a release check cannot read the feed
- **THEN** the head mark names its driver and host, and the next good read clears it
#### Scenario: An unused MCP server is not a lost reach
- **WHEN** `assistant.allowedTools` names the servers reads use and the CLI lists another needing a login
- **THEN** the header shows no mark
#### Scenario: A connector still connecting
- **WHEN** a read starts while an account's MCP connector is still connecting
- **THEN** the read waits for it, and the header shows no mark
