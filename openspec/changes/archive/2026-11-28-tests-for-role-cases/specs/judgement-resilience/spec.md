## MODIFIED Requirements

### Requirement: A role's eval runs when its brief changes
`roleEval -Prole=session` SHALL read each lifecycle step of `roles/session/brief.md.dist` against `roles/session/eval/*.yml`,
each a step's facts, what the session's commands showed and the report expected. `testsFor` SHALL name `roleEval -Prole=<id>`
for a change to a role's `.dist` file or eval case, where `roles/<id>/eval` exists. For an eval case it SHALL also name
each root `*CasesTest`, which loads role cases.

#### Scenario: The session brief changes
- **WHEN** `roles/session/brief.md.dist` changes
- **THEN** `testsFor` names `roleEval -Prole=session`
- **AND** its ship cases expect CI_POLLING: a clean green tree, a retried push, uncommitted changes, a running pipeline

#### Scenario: A role's eval case is added
- **WHEN** `roles/master/eval/30-a-case.yml` is added
- **THEN** `testsFor` names `roleEval -Prole=master` and `MasterCasesTest`, which counts the cases
