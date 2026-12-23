## MODIFIED Requirements
### Requirement: Components ship as the files that run
The board SHALL render Preact components written with `htm`, served from `board/vendor/` byte for byte as the npm registry published them.
The page's import map resolves them. A page SHALL load nothing from outside the jar. The board's code and styles SHALL weigh under 224 KB,
the style book not counted (`BoardAssetsTest`). A manifest and two PNG icons from the jar make it installable from the URL the banner prints.
#### Scenario: A shipped file is not what ships
- **WHEN** `vendor/preact.mjs` differs from the published 11.2.0 by one byte; **THEN** `BoardAssetsTest` fails naming the file
- **WHEN** a page under `board/` loads a script or a stylesheet from `https://` **THEN** `BoardAssetsTest` fails
- **WHEN** a human installs the board from Chrome or Safari
- **THEN** it opens in its own window at `/`, and `GET /manifest.webmanifest` answers `application/manifest+json`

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

### Requirement: Three timers remain
Three timers SHALL remain, counted by `board-timers`. `ui/controls.js` repaints every 15s, for the ACTIVE clock. `ui/tabs.js` re-reads the
peek and the Session tab's window list every 5s. `ui/followup.js` repaints an open report every 3s, for 5 minutes at most after a typed line.
#### Scenario: A typed line gets no answer
- **WHEN** a line typed at an open report gets no answer within 5 minutes **THEN** the board stops repainting and a toast says the session is silent
