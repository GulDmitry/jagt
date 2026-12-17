## MODIFIED Requirements

### Requirement: A lost reach shows in the board's head
Where jagt cannot reach a code host, an MCP server or the release feed, the header SHALL show ONE mark naming driver
and host. Its hover gives the fix command and the next probe's time, if scheduled. It replaces the per-card `DEPLOY_UNREAD`
stop on that cause and wears the broken colour. Pressing the mark SHALL open its full error as selectable text in the report dialog,
and `login` SHALL be that dialog's button, opening the driver's login as a Session tab window's process, never a keystroke.
#### Scenario: The code host's CLI is signed out
- **WHEN** the code host's CLI is signed out of `git.example.invalid` while ABC-42 and ABC-43 are deployed
- **THEN** no card stops; the header says the CLI is not logged in there, its hover the driver's login command
#### Scenario: The human logs in
- **WHEN** the human presses the mark and then the dialog's login button and signs in; **THEN** the next deploy read through that CLI on that host clears the mark, with no restart
#### Scenario: No command can fix it
- **WHEN** the CLI is not installed; **THEN** the mark names it, its dialog holds the error and has no login button
#### Scenario: An error is copied from its mark
- **WHEN** the human presses the mark; **THEN** the dialog shows the full error as selectable text, a copy of it pastes the same text, and it stays while the pointer moves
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
