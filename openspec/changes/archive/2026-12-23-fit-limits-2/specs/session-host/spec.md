## MODIFIED Requirements

### Requirement: A session's liveness is one value derived from its stored signs
`flow/session/Liveness` SHALL be the only place that names a session's phase, a pure function of the signs the reducer stored on the task
([0316](../../../docs/decisions/0316-session-liveness-is-one-value-derived-from-signs.md)). A hook event, or for a CLI with none its driver
reading its own log and the window's process, SHALL reach the reducer as the same `SessionSign`. The reducer SHALL drop a sign read off a session
that has since started over.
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

## ADDED Requirements

### Requirement: A screen, a transcript or a window never decides liveness
A screen, a transcript or a window MUST NOT decide liveness in a use case; they are read for a human.
`phase-literals-outside-liveness` and `liveness-readers` hold it.
#### Scenario: A window decides a phase
- **WHEN** a use case reads a window's screen to decide a session's phase
- **THEN** `liveness-readers` fails
