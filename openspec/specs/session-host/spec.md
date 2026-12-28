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

### Requirement: jagt's herdr runs on a config jagt ships
jagt SHALL start and attach its herdr with `HERDR_CONFIG_PATH` naming `jagt-config.toml` in herdr's home.
It writes that file from the config it ships before it starts a server. The shipped config SHALL set the sidebar rows of `[ui.sidebar.agents]` and
`[ui.sidebar.spaces]` to each task's tab and state. jagt SHALL never read or write the user's `config.toml`.
`jagt.desktop.yml.dist` SHALL name the tweaks it recommends for the user's own herdr; jagt applies none.
#### Scenario: The server reads the config jagt ships
- **WHEN** jagt starts its herdr session
- **THEN** the server runs with `HERDR_CONFIG_PATH` naming the file jagt wrote, and the user's `config.toml` is unchanged

### Requirement: A herdr nudge goes through the agent prompt
A nudge SHALL go through herdr's `agent.prompt` with a `wait` (`until`, `timeout_ms`); a wait that ran out still sent it.
`agent_blocked` SHALL count as a failed nudge. A pane whose agent herdr does not know (`agent_not_found`) SHALL get the keystrokes.
tmux keeps sending keys.
#### Scenario: A nudge goes through the agent prompt
- **WHEN** jagt nudges a herdr session whose agent is not blocked - **THEN** `agent.prompt` carries the message with its wait, and the nudge is sent
- **WHEN** herdr replies `agent_blocked` - **THEN** the nudge failed and nothing was sent
- **WHEN** herdr knows no agent in the pane - **THEN** the message is typed and Enter pressed

### Requirement: A herdr window's end is heard from its events
The herdr session host SHALL subscribe through `events.subscribe` from an `@EventListener` that starts once per session.
It SHALL run the reconcile job at once on each `pane.exited` and `pane.closed`.
An `events_lost` error SHALL close that connection; jagt then resubscribes, waits for `subscription_started`
and reconciles with one `session.snapshot`. tmux keeps polling.
#### Scenario: A herdr pane exits or closes
- **WHEN** a herdr task window's process exits or its pane closes - **THEN** jagt runs the reconcile job at once
- **WHEN** a reconcile run is already running - **THEN** the event starts no second run
#### Scenario: The event stream is lost
- **WHEN** herdr answers `events_lost` - **THEN** jagt reads no more of that connection
- **WHEN** jagt subscribes again and its snapshot lacks a pane the last snapshot held - **THEN** jagt runs the reconcile job at once

### Requirement: A herdr project workspace mirrors its tasks
Each project with a running task SHALL have a workspace labelled `project <name>`,
holding a tab per task id that runs `terminal attach` on the task's terminal.
The session's workspace SHALL keep every task's tab.
A project's workspace SHALL open with its first task and close with its last: herdr closes a workspace with its last tab.
Starting a task over SHALL replace its mirror tab; a mirror herdr refuses SHALL log `project view failed` and never stop the task.
#### Scenario: Two projects each run a task
- **WHEN** ABC-1 of project alpha and XYZ-2 of project beta run
- **THEN** the session's workspace holds both tabs, `project alpha` holds ABC-1 alone and `project beta` holds XYZ-2 alone

#### Scenario: A project's tasks end
- **WHEN** project alpha runs ABC-1 and ABC-3, and ABC-1's windows close
- **THEN** `project alpha` holds ABC-3 alone
- **WHEN** ABC-3's windows close as well **THEN** `project alpha` is gone and `project beta` stays

#### Scenario: A task starts over
- **WHEN** ABC-1 of project alpha opens its window again
- **THEN** `project alpha` holds one tab ABC-1

#### Scenario: herdr refuses a mirror
- **WHEN** herdr refuses the call making ABC-1's mirror tab
- **THEN** ABC-1 runs, `project view failed` is logged with the cause, and no project workspace holds ABC-1

### Requirement: A herdr task's state reaches the sidebar
`YourMoveJob` SHALL, on each tick, report each task's status label and its owner to the task's window (`reportTaskState`).
herdr's host SHALL send them as the pane tokens `jagt_status` and `jagt_move`; a row of `[ui.sidebar.agents]` in the shipped config SHALL show
`$jagt_status` and `$jagt_move`. A task with no window shows nothing; a report herdr refuses SHALL log `task state report failed` and decide nothing.
#### Scenario: A task's state is reported
- **WHEN** ABC-1 runs in a herdr window and its status label reads `In progress` with the agent to move
- **THEN** its pane holds `jagt_status` `In progress` and `jagt_move` `agent`

#### Scenario: A task has no window
- **WHEN** ABC-1 has no herdr window and the job reports its state
- **THEN** nothing is sent and nothing is logged

#### Scenario: herdr refuses a state report
- **WHEN** herdr refuses the call carrying ABC-1's state
- **THEN** `task state report failed` is logged with the cause and ABC-1 runs on

#### Scenario: The shipped config names the tokens
- **WHEN** jagt writes the config it ships
- **THEN** a row of `[ui.sidebar.agents]` holds `$jagt_status` and `$jagt_move`

### Requirement: A command in flight is work, not silence
`SessionProbe` SHALL read the window's command in flight (`WindowScreen.agentCommand`): the oldest process below the agent started after
its last sign, in a turn with no halt standing. It is named by its executable, never its arguments. While one runs no quiet counts;
the clock counts from its exit. A command with no sign for `agent.commandHang` (default 1h; 0: never) is quiet, its cause naming it and its age.
#### Scenario: A long command
- **WHEN** the agent runs a command past the quiet threshold **THEN** the card reads `agent working, running a command`; no NEEDS YOU, no notification
- **WHEN** it exits and nothing moves for the threshold **THEN** `NEEDS YOU: session silent` counts from the exit
- **WHEN** a command runs past `agent.commandHang` with no sign **THEN** NEEDS YOU names it and its age, once; its exit or any sign clears it

### Requirement: The chart takes its session phases from flow/session
`flow/session` SHALL give the chart's session region its initial phase and the phase each sign and each read leads to (`SessionPhase.after`);
no main class outside `flow/session` names a `SessionPhase` value (`phase-literals-outside-liveness` at 0).
Signs stamped at one instant SHALL give the phase of the highest-ranking one, whatever arrived first.
A lower sign keeps its other effects; each sign of the instant needs an edge from the phase before it.
#### Scenario: Signs of one instant arrive in any order
- **WHEN** ABC-42's session stores any signs stamped at one instant, in any order
- **THEN** every order gives the same phase from `Liveness.phase`
#### Scenario: A tie goes to the higher-ranking sign
- **WHEN** two signs are stamped at one instant, in either order
- **THEN** the higher-ranking one decides the phase
- **AND** the ranks, high to low: restart, end, start of work, failed turn, ended turn, call or tool use
