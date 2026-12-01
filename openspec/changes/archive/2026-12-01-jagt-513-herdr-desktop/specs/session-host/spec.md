## MODIFIED Requirements

### Requirement: The session host is chosen by a key, tmux the default
`orchestrator.multiplexer` SHALL be `tmux` or `herdr`, unset `tmux`; a vendor's name is a value, never part of a key outside its own block.
The tool not chosen SHALL have no beans: `SessionHost`, `WindowStream`, `ReadScope` and its startup check.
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
