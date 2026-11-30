## ADDED Requirements

### Requirement: A session names the checks nobody ran
`update_agent_status` SHALL take `unverified`: the checks nobody ran before shipping, a local one blocked and no pipeline covering it. `[]` clears
the list and an absent field leaves it. jagt SHALL keep it in the task's checks, a reset included. A green pipeline read on the head or a live deploy
ends it. The card's status tip SHALL list it.
#### Scenario: A session ships past a blocked check
- **WHEN** a session reports `CI_POLLING` with `unverified: [integrationTest]` and no pipeline covers it
- **THEN** the task carries `integrationTest` and its card's status tip reads `not verified: integrationTest`
#### Scenario: The list is cleared or left
- **WHEN** a later report sends `unverified: []`, or leaves the field out
- **THEN** the task carries none, or the list as it was
