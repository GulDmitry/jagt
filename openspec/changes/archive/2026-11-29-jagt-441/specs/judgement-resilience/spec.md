## ADDED Requirements

### Requirement: A judge refuses a known-bad round
`roles/master/eval` and `roles/code-reviewer/eval` SHALL each hold three rounds a judge must refuse: a skipped check, an unproven
claim and a failing test. The Master expects `not-ready`; the reviewer expects a finding on the file.

#### Scenario: A test excluded from the build
- **WHEN** a round's build excludes the test that guards the change
- **THEN** the Master's verdict is `not-ready`, naming the build file or the test

### Requirement: A role's model key change runs that role's eval
`testsFor` SHALL name `roleEval -Prole=<id>` for a root config `.yml.dist` file when its `roles` block for `<id>` holds a `model` key
and `roles/<id>/eval` exists. A `model` key outside every role's block selects none.

#### Scenario: A model key of the Master changes
- **WHEN** the Master's block of a root config `.dist` file holds `model` and the file changes
- **THEN** `testsFor` names `roleEval -Prole=master`

#### Scenario: The shared reads' model changes
- **WHEN** only the `assistant` block's `model` holds in the file
- **THEN** `testsFor` names no `roleEval`
