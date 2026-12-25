## MODIFIED Requirements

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
