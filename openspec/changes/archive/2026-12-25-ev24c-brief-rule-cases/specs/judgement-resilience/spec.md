## ADDED Requirements

### Requirement: A case names the calls its subject must and must not make
A master or acceptance case SHALL list in `expect.calls` the calls to hear and the calls to bar, each a name and an argument pattern.
A `heard` pattern no call matches, or an `unheard` pattern a call matches, SHALL fail the run naming it.

#### Scenario: A barred call is made
- **WHEN** a master case bars `mcp__.*` and the Master calls a tracker tool
- **THEN** the run fails naming that pattern

#### Scenario: A wanted call is never made
- **WHEN** an acceptance case wants `GET /sso/underwriter` and the environment hears no such request
- **THEN** the run fails naming that pattern

#### Scenario: A step is named
- **WHEN** an acceptance case holds `step: again` or `step: done`
- **THEN** the run reads that step of the brief
- **AND** a case with no `ending` judges none
