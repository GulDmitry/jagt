## ADDED Requirements

### Requirement: A hand-back carries a report template
`projects.<p>.reportTemplate` SHALL name, in order, the sections a hand-back of the task's primary project carries; empty by default.
`update_agent_status` SHALL take `reportSections`, section name to text. A REVIEW_PENDING report missing a named section, or giving it empty,
SHALL be refused as `validation` naming each. The ship instruction SHALL name the sections in order for the request's description,
then the line `Review verdict: <verdict>`.
#### Scenario: A section missing
- **WHEN** `reportTemplate` is `[Behaviour, Risks]` and `reportSections` holds `Behaviour` only **THEN** it is refused as `validation` naming `Risks`
#### Scenario: Every section given
- **WHEN** a hand-back carries text for every listed section **THEN** it lands as before
#### Scenario: No template
- **WHEN** a project lists no `reportTemplate` **THEN** its hand-back and ship behave as before
#### Scenario: A ship of a templated project
- **WHEN** you `ship ABC-42` of a project listing `reportTemplate: [Behaviour, Risks]`
- **THEN** it names them in that order and a last line `Review verdict: ready`, or `none` where the Master has not read the round
