## MODIFIED Requirements
### Requirement: Only blocking, wrong and unproven stop a round
A plan or round SHALL be ready unless a finding is blocking, wrong or unproven, the last a `show:` request. Only correctness or a stated requirement
SHALL stop one; wording, glossary and style SHALL be noise. Advice SHALL be a `#` line in `master-review.md`. Its findings SHALL go back to the
session, in any mode, and the task to `IN_PROGRESS`, until the round ceiling stops it; a finding is the same by file, anchor and kind
(`MasterDecisions`).
#### Scenario: Only advice is ready, a bug test red for another reason is not
- **WHEN** findings are only unguarded, noise or an unproven premise **THEN** the round is ready
- **WHEN** a bug fix's test fails before the fix, but not with the signal the report names **THEN** it is wrong, not ready
#### Scenario: A round is not ready
- **WHEN** a plan or round has a blocking, wrong or unproven finding
- **THEN** the fix is read anew; one with an earlier round's file, anchor and kind goes back `[repeat]`, reworded or not
- **AND** a round of only repeats is a round like any, toward the ceiling that stops the task for you, never a question
- **AND** a verdict `ready` beside such a finding is refused in the turn ([judgement-resilience](../judgement-resilience/spec.md))
- **AND** a plan review returns every finding in one round; a plan still holding findings after its second round is one question to you
- **AND** the session fixes every instance its diff holds of a finding's pattern, not only the one cited
#### Scenario: A skipped check or an unasked removal
- **WHEN** a round skipped the acceptance check **THEN** it is not ready, or a question where it cannot be
- **WHEN** it removes an endpoint or version unasked **THEN** it is a question, not a verdict
#### Scenario: A side change
- **WHEN** a fix in a file ABC-42 changes is named on a `side-change:` line of `task_notes.md` **THEN** it is no `unasked scope`
- **WHEN** one is unnamed, or elsewhere and fixing no gap stopping the build or checks **THEN** it is `unasked scope`
