# session-host Specification

## Purpose
Holds which session host keeps the agents running, chosen by a key; read it before changing tmux or herdr handling.

## Requirements

### Requirement: The session host is chosen by a key, tmux the default
`orchestrator.multiplexer` SHALL be `tmux` or `herdr`, unset `tmux`; a vendor's name is a value, never part of a key outside its own block.
The tool not chosen SHALL have no beans: its window roles, `WindowStream`, `ReadScope` and its startup check.
A chosen herdr SHALL be one the startup check finds, naming `orchestrator.herdr.command`.
`viewer.session` SHALL name the session either tool runs; settings sit in `tmux: {command, socket}` and `herdr: {command, home}`.

#### Scenario: The key is unset, herdr, or herdr is not installed
- **WHEN** `multiplexer` is unset - **THEN** every task runs in a tmux window as before
- **WHEN** `multiplexer` is `herdr` and a task starts - **THEN** its session runs in a herdr tab; Focus selects it and raises the viewer
- **WHEN** `multiplexer` is `herdr` and the binary is on neither PATH nor the usual install directories
- **THEN** startup is refused naming `orchestrator.herdr.command` and the binary

#### Scenario: Herdr speaks another protocol
- **WHEN** `multiplexer` is `herdr` and `herdr api schema --json` reports another `protocol`, an unreadable answer or fails
- **THEN** startup is refused naming `orchestrator.herdr.command`, the protocol found and the one expected

#### Scenario: The desktop starter chooses herdr
- **WHEN** `jagt.yml` is `jagt.desktop.yml.dist` copied unchanged
- **THEN** sessions run in herdr

#### Scenario: The session has a name
- **WHEN** `jagt.yml` sets `multiplexer: herdr` and `viewer.session: agents`
- **THEN** herdr runs every session under the name `agents`

### Requirement: A viewer is a herdr client, not a terminal holding its command
Before a task starts or Focus raises the viewer, jagt SHALL read the process table.
It SHALL open the viewer unless a process whose own executable is herdr runs `session attach <session>`.
#### Scenario: The attach client exited and its terminal stays
- **WHEN** only a terminal process carrying `herdr session attach jagt` as an argument runs
- **THEN** jagt opens the viewer again in the same terminal instance

### Requirement: A herdr window is a tab named for its task
A herdr window SHALL be a tab labelled with its name, in the workspace labelled with the session. Opening one SHALL first close any same-named tab.
The agent's line SHALL replace the tab's shell and end in a 15s tail, after which the tab closes with no shell left. A revived window SHALL
re-enter (`AgentLaunch.reviveCommand`).

#### Scenario: A herdr window opens, exits or is revived
- **WHEN** a task opens a window whose name a tab already holds - **THEN** that tab is closed and one tab holds the name
- **WHEN** the agent exits - **THEN** the tab shows the tail for 15s and closes, and until then reads as a dead shell
- **WHEN** the server was lost and a session is revived - **THEN** the revived session re-enters with its revive command

### Requirement: A herdr read decides only what it read
Liveness SHALL be a foreground process other than the pane's own. No herdr socket, or a refused connection, SHALL list no window; any other
failed read SHALL be unknown, deciding nothing as with tmux. A job run SHALL list the session once for all its tasks (`ReadScope`). A window's
last activity SHALL be the time jagt last saw its screen change, which herdr does not report.

#### Scenario: A herdr window cannot be listed or its screen is read again
- **WHEN** herdr cannot list the session's tabs for any cause but an absent server
- **THEN** jagt opens and closes no tab, and logs `herdr windows unreadable` with the cause
- **WHEN** a screen is first read, then read again unchanged, then changed
- **THEN** its activity is the first read's time, unchanged, then the changing read's time

#### Scenario: closing an absent tab is a quiet success
- **WHEN** herdr refuses `tab.close` because the tab is already gone (`tab_not_found`)
- **THEN** jagt counts the window closed and logs no warning

### Requirement: A renamed key reads as its old name until a release drops it
`sessionHost`, `tmuxCommand`, `tmuxSocket`, `viewer.tmuxSession`, `kittyCommand` and `kittyFontSize` SHALL read as `multiplexer`,
`tmux.command`, `tmux.socket`, `viewer.session`, `kitty.command` and `kitty.fontSize` until release 0.32.0 drops them;
the new key wins where both are written.
Startup SHALL warn once per old key written, naming its new key and that release.
#### Scenario: An old key is written
- **WHEN** `jagt.yml` still sets `sessionHost`, `tmuxCommand`, `tmuxSocket`, `viewer.tmuxSession`, `kittyCommand` or `kittyFontSize`
- **THEN** it takes effect as the new key and startup names each new key once
#### Scenario: Both spellings are written
- **WHEN** `jagt.yml` sets `viewer.tmuxSession: old` and `viewer.session: new`
- **THEN** the session is `new`

### Requirement: A session's liveness is one value derived from its stored signs
`flow/session/Liveness` SHALL be the only place that names a session's phase, a pure function of the signs the reducer stored on the task
([0316](../../../docs/decisions/0316-session-liveness-is-one-value-derived-from-signs.md)). A hook event SHALL reach the reducer as a `SessionSign`.
For a CLI with no hook, its driver reading its own log and the window's process SHALL reach it as the same `SessionSign`.
The reducer SHALL drop a sign read off a session that has since started over.
#### Scenario: One sign sequence, one phase
- **WHEN** a halt and a later quiet are stored on ABC-42's session, in any order of arrival, and the backend restarts
- **THEN** every reader gets the same phase from `Liveness.phase`
#### Scenario: A sign of a replaced session
- **WHEN** a sign read off ABC-42's first session lands after the session started over
- **THEN** the reducer drops it and the phase does not change
#### Scenario: A CLI with no hook event
- **WHEN** a CLI sends no hook event and its log is newer than the last sign
- **THEN** the read carries the log's time as a sign and the phase is derived as for a hooked CLI
#### Scenario: A reader names a phase
- **WHEN** a main class outside `flow/session` names a `SessionPhase` value, or reads a screen, transcript or window and names a phase
- **THEN** `phase-literals-outside-liveness` or `liveness-readers` fails

### Requirement: A screen, a transcript or a window never decides liveness
A screen, a transcript or a window MUST NOT decide liveness in a use case; they are read for a human.
`phase-literals-outside-liveness` and `liveness-readers` hold it.
#### Scenario: A window decides a phase
- **WHEN** a use case reads a window's screen to decide a session's phase
- **THEN** `liveness-readers` fails
