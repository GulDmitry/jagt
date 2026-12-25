## ADDED Requirements

### Requirement: A brief rule names the eval case that exercises it
A line of a role's `brief.md.dist` or `cases.md.dist` with `must`, `never`, `always` or `only` SHALL be named by a `covers:` fragment of
a case under `roles/<role>/eval`; a fragment SHALL name a rule line of its role (`brief-rule-has-eval-case`).

#### Scenario: A rule line has no case
- **WHEN** a rule line of a brief is named by no `covers:` fragment of its role's cases
- **THEN** `brief-rule-has-eval-case` counts it, a ratchet that only falls

#### Scenario: A fragment names no rule
- **WHEN** a case's `covers:` fragment is a substring of no rule line of its role after whitespace is folded
- **THEN** `brief-rule-has-eval-case` counts the fragment
