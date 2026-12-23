## ADDED Requirements
### Requirement: A session's plan names where its task sits
A task session's `plan.md` SHALL name the spec requirement it continues and, for a bug, its module, its architecture kind and whether the fix stays in
today's architecture, as the project's own specs and docs say, none where it has none. The Master SHALL answer not ready, naming the missing line.
A fix needing a new architectural pattern SHALL be `outcome=question` before any code.
#### Scenario: A bug plan omits its place, or the fix needs a new pattern
- **WHEN** a bug's `plan.md` names no module, or not whether the fix stays in today's architecture
- **THEN** the Master answers not ready, naming the missing line
- **WHEN** a session's fix needs a new architectural pattern **THEN** it reports `outcome=question` before any code
