## ADDED Requirements

### Requirement: A command in flight is work, not silence
`SessionProbe` SHALL read the window's command in flight (`WindowScreen.agentCommand`): the oldest process below the agent started after
its last sign, in a turn with no halt standing. It is named by its executable, never its arguments. While one runs no quiet counts;
the clock counts from its exit. A command with no sign for `agent.commandHang` (default 1h; 0: never) is quiet, its cause naming it and its age.
#### Scenario: A long command
- **WHEN** the agent runs a command past the quiet threshold **THEN** the card reads `agent working, running a command`; no NEEDS YOU, no notification
- **WHEN** it exits and nothing moves for the threshold **THEN** `NEEDS YOU: session silent` counts from the exit
- **WHEN** a command runs past `agent.commandHang` with no sign **THEN** NEEDS YOU names it and its age, once; its exit or any sign clears it
