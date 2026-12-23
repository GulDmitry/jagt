## MODIFIED Requirements

### Requirement: A Master read is charged under the kind of call it was
Each read SHALL be metered and logged by its kind: a round `MASTER_REVIEW`, a plan `MASTER_PLAN`, an answer `MASTER_ANSWER`. A stopped task SHALL be
`MASTER_STOP`, a stop triage `STOP_TRIAGE`, the code reviewer's read of a request `REVIEW_SWEEP`. The `master` spend line SHALL sum every Master kind.
The `assistant call tokens` line SHALL carry `promptChars`, the appended prefix's `prefixChars` and the tool results' `resultChars`.
#### Scenario: A plan is read
- **WHEN** the Master reads the plan of ABC-42 **THEN** it is charged and logged as `MASTER_PLAN`, never as `MASTER_REVIEW`
