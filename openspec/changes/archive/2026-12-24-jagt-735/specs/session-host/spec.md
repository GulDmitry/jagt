## ADDED Requirements

### Requirement: jagt's herdr runs on a config jagt ships
jagt SHALL start and attach its herdr with `HERDR_CONFIG_PATH` naming `jagt-config.toml` in herdr's home, a file it writes from the
config it ships before it starts a server. The shipped config SHALL set the sidebar rows of `[ui.sidebar.agents]` and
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
The herdr session host SHALL subscribe through `events.subscribe`, from an `@EventListener` that starts once per session, and run the
reconcile job at once on each `pane.exited` and `pane.closed`. An `events_lost` error SHALL close that connection; jagt then resubscribes,
waits for `subscription_started` and reconciles with one `session.snapshot`. tmux keeps polling.
#### Scenario: A herdr pane exits or closes
- **WHEN** a herdr task window's process exits or its pane closes - **THEN** jagt runs the reconcile job at once
- **WHEN** a reconcile run is already running - **THEN** the event starts no second run
#### Scenario: The event stream is lost
- **WHEN** herdr answers `events_lost` - **THEN** jagt reads no more of that connection
- **WHEN** jagt subscribes again and its snapshot lacks a pane the last snapshot held - **THEN** jagt runs the reconcile job at once
