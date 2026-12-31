## MODIFIED Requirements

### Requirement: Acceptance supplies a bug's reproduction environment and flow
Acceptance SHALL supply the environment a bug's reproduction runs on: the `environments` allow-list of its `role.yml`, never a second list.
The session brief SHALL name it. Where the reproduction names a flow path, the check SHALL run that flow on a listed environment and expect a pass.
#### Scenario: A bug whose reproduction names a flow
- **WHEN** ABC-42 is a bug, its plan's `## Reproduction` names flow `flows/abc-42.spec` and the fix is deployed
- **THEN** acceptance runs that flow on a listed environment and a pass makes the criterion met
- **WHEN** that flow fails **THEN** the criterion is not met, citing the flow
- **WHEN** acceptance lists `https://stage.example.com` and ABC-42's session is briefed **THEN** the brief names it as where `## Reproduction` runs
