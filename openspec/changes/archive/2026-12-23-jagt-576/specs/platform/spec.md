## ADDED Requirements
### Requirement: Every board requirement holds on every host
A board requirement SHALL hold on a desktop and on a server, or name the host seam whose `No*` driver withdraws it.
The seams are `TerminalDriver`, `EditorDriver` and `Supervisor`.
The board reads no platform, terminal, editor or starter; it renders what `/api/tasks` offers (`hostblind.test.js`, `HostPortGatesFitness`).

#### Scenario: No terminal
- **WHEN** the starter sets terminal none
- **THEN** the board offers no focus verb and the legend shows no Focus row

#### Scenario: No editor
- **WHEN** the starter sets editor none
- **THEN** diff is not offered and the Diff tab still reads the change

#### Scenario: No supervisor
- **WHEN** the starter sets supervisor none
- **THEN** supervise and restart are not listed

#### Scenario: A board file reads the host
- **WHEN** a board file reads platform, terminal, editor or a starter
- **THEN** the board scan test fails naming the file

## MODIFIED Requirements
### Requirement: Only terminal none opens no viewer
`none` is the only way to open no window: it opens no viewer, logs the attach command, and needs no terminal binary.
A `kitty` or `ghostty` driver SHALL always open its viewer. `orchestrator.openTerminalWindow` is retired:
startup is refused naming `terminal: none`.

#### Scenario: focus with no terminal
- **WHEN** `orchestrator.terminal` is `none`
- **THEN** the board offers no focus verb and the startup note names `orchestrator.terminal` as the key that enables it

#### Scenario: the retired window key
- **WHEN** `orchestrator.openTerminalWindow` is set
- **THEN** jagt does not start and the problem names `terminal: none`

#### Scenario: no terminal on Linux with no kitty
- **WHEN** `orchestrator.terminal` is `none` on a Linux host with no kitty installed
- **THEN** jagt starts, no kitty is checked for, and a viewer open logs the attach command
