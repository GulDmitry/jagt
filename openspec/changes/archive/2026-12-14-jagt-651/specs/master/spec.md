## ADDED Requirements

### Requirement: A Master read is charged under the kind of call it was
Each read SHALL be metered and logged under the kind of call it was: a role's review of a round `MASTER_REVIEW`, a plan `MASTER_PLAN`, an answer `MASTER_ANSWER`, a stopped task `MASTER_STOP`, a stop triage `STOP_TRIAGE`, the code reviewer's read of a request `REVIEW_SWEEP`.
The `master` spend line SHALL sum every Master kind.

#### Scenario: A plan is read
- **WHEN** the Master reads the plan of ABC-42
- **THEN** the read is charged and logged as `MASTER_PLAN`, never as `MASTER_REVIEW`
