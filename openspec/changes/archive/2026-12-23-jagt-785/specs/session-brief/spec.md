## ADDED Requirements
### Requirement: A plan is necessary and sufficient
`plan.md` SHALL drop each line the approval survives without and state each fact once: criteria, steps, probes and the file list never restate one another.
It SHALL read in one pass. No required field is dropped for length. The Master SHALL answer not ready, naming the repeated line, for a plan breaking this.
#### Scenario: A fact stated twice
- **WHEN** ABC-42's plan states a rule in its criteria and again in its steps **THEN** the Master answers not ready, naming the repeated line
#### Scenario: Each required field once
- **WHEN** ABC-42's plan holds each required field once **THEN** the Master approves it without a length objection
