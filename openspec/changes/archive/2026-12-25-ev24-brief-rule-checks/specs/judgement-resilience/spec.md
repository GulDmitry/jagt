## MODIFIED Requirements

### Requirement: A brief rule names the eval case that exercises it
A rule line is a line of a role's `brief.md.dist` or `cases.md.dist` with `must`, `never`, `always` or `only`.
A `covers:` fragment SHALL name each rule line, and each fragment SHALL name a rule line of its role.
A fragment sits in a case under `roles/<role>/eval` or in a row of `brief-rule-checks.yml`.
Such a row names the unit test that pins the code enforcing the rule.
`brief-rule-has-eval-case` counts both breaks, and a row whose test method no test source holds.

#### Scenario: A rule line has no case
- **WHEN** a rule line of a brief is named by no `covers:` fragment of its role's cases
- **THEN** `brief-rule-has-eval-case` counts it, a ratchet that only falls

#### Scenario: A fragment names no rule
- **WHEN** a case's `covers:` fragment is a substring of no rule line of its role after whitespace is folded
- **THEN** `brief-rule-has-eval-case` counts the fragment

#### Scenario: A rule line a unit test pins
- **WHEN** a row of `brief-rule-checks.yml` names a role's rule fragment and an existing test method
- **THEN** the rule line holding the fragment is covered

#### Scenario: A declared check names no test
- **WHEN** a row of `brief-rule-checks.yml` names a test method no test source holds
- **THEN** `brief-rule-has-eval-case` counts the row

### Requirement: A role's eval runs when its brief changes
`roleEval -Prole=session` SHALL read each lifecycle step of `roles/session/brief.md.dist` against `roles/session/eval/*.yml`,
each a step's facts, what the commands showed and the report expected. `testsFor` SHALL name `roleEval -Prole=<id>`
for a change to a role's `.dist` file or eval case, where `roles/<id>/eval` exists, and for a case each root `*CasesTest`.
A case whose model gives no answer inside the wait SHALL fail after that one wait, never retried.

#### Scenario: A session case judges the report's message
- **WHEN** a session case's `expect` holds `messageMatches`, `messageOmits` or `maxMessageWords`
- **THEN** the run fails unless the message holds every `messageMatches` pattern, no `messageOmits` pattern and at most that many words
- **AND** a `status` or `outcome` the case leaves out is not judged
