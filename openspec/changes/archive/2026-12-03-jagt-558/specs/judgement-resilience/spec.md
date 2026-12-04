## MODIFIED Requirements

### Requirement: A role's eval runs when its brief changes
`roleEval -Prole=session` SHALL read each lifecycle step of `roles/session/brief.md.dist` against `roles/session/eval/*.yml`,
each a step's facts, what the session's commands showed and the report expected. `testsFor` SHALL name `roleEval -Prole=<id>`
for a change to a role's `.dist` file or eval case, where `roles/<id>/eval` exists. For an eval case it SHALL also name
each root `*CasesTest`, which loads role cases. A case whose model gives no answer inside the wait SHALL fail after that one
wait, never retried, so a shard's result is written inside the run's hang guard.

#### Scenario: The session brief changes
- **WHEN** `roles/session/brief.md.dist` changes
- **THEN** `testsFor` names `roleEval -Prole=session`
- **AND** its ship cases expect CI_POLLING: a clean green tree, a retried push, uncommitted changes, a running pipeline

#### Scenario: A role's eval case is added
- **WHEN** `roles/master/eval/30-a-case.yml` is added
- **THEN** `testsFor` names `roleEval -Prole=master` and `MasterCasesTest`, which counts the cases

#### Scenario: A case's model never answers
- **WHEN** one eval case's model call gives no answer inside the wait
- **THEN** that case fails after its first wait, with the stall counted in its stats record
- **AND** the other cases and shards finish and write their results
