## ADDED Requirements

### Requirement: The chart takes its session phases from flow/session
`flow/session` SHALL give the chart's session region its initial phase and the phase each sign and each read leads to (`SessionPhase.after`);
no main class outside `flow/session` names a `SessionPhase` value (`phase-literals-outside-liveness` at 0).
Signs stamped at one instant SHALL give one phase in any order of arrival, where at most one of them is no call and no tool use;
an end and a restart, or a halt and the start of work, stamped at one instant leave the later arrival's phase.
#### Scenario: Signs of one instant arrive in any order
- **WHEN** ABC-42's session stores a call, a tool use and a turn end stamped at one instant, in any order
- **THEN** every order gives the same phase from `Liveness.phase`
#### Scenario: An end and a restart of one instant
- **WHEN** ABC-42's session stores an end and a restart stamped at one instant
- **THEN** the later arrival decides the phase
