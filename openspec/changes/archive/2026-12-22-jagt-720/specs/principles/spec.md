## ADDED Requirements

### Requirement: A configured behaviour is no defect
A behaviour the human's config or choice produces SHALL be reported as configured, naming its key and file.
It SHALL NOT be filed as a defect, fixed or blamed on the human.
The Master and triage briefs SHALL carry the rule; a defect is only where jagt failed to surface the behaviour.

#### Scenario: A wait comes from the human's config
- **WHEN** a task waits at a step `roles.master.mine` keeps for the human
- **THEN** the report names `roles.master.mine` and its file and calls the wait configured, with no defect, fix or blame

#### Scenario: The human calls designed behaviour a bug
- **WHEN** the human reports behaviour that works as designed or configured as a bug
- **THEN** the answer shows the evidence (key, spec requirement, code site) and no code changes
