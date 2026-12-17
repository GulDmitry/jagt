## MODIFIED Requirements

### Requirement: In act the Master moves for you
With `roles.master.mode: act` the Master SHALL ship a `ready` round, approve a plan that holds as `approve-plan` does, and answer a question. It
SHALL press `add-repo` for a repository a session asked for (`MasterRepoJob`) and deploy a `REVIEWED` or `APPROVED` task once (`MasterDeployJob`).
It SHALL deploy nothing while checks nobody ran stand. It SHALL decide a stop for a suspected loop ([task-stops](../task-stops/spec.md));
`mine: [lift]` keeps it yours. Unset, the mode is `act`.
#### Scenario: What it presses in act
- **WHEN** a task reaches `REVIEWED` or `APPROVED`
- **THEN** the Master deploys it, never reverts, unless `mine: [deploy]`; unset is `mine: [plan, replan, deploy, revert]`, `[]` hands it the press
- **WHEN** the press is refused, as a deploy of ABC-42 with no commit beyond dev
- **THEN** one WARN names the task, the verb and the cause, no ERROR; the other tasks of the tick are still served
- **WHEN** a hand-back has nothing new to ship: branch pushed unchanged, nothing uncommitted, no replies drafted
- **THEN** it waits on the request's checks (`CI_POLLING`), the next read lands `REVIEWED`, the Master deploys; unpushed or uncommitted work is due
- **WHEN** its pre-ship read is pending, or the replies drafted are held for you
- **THEN** it presses nothing and the task waits for you; the read recorded makes it press once; each verdict pressing nothing logs its cause
- **WHEN** the task carries `unverified: [lint]` and no pipeline read on its head is green
- **THEN** neither the Master nor `deploy.onApproval` deploys it; a green read releases it, and your own `deploy` is the acceptance
- **WHEN** replies are drafted
- **THEN** it ships or holds as P1 to P5 and B1 of [review-actors](../review-actors/spec.md) say, never by a rule of its own

### Requirement: Only blocking, wrong and unproven stop a round
A plan or round SHALL be ready unless a finding is blocking, wrong or unproven, the last a `show:` request. Only
correctness or a stated requirement SHALL stop one; wording, glossary and style SHALL be noise. Advice SHALL be a `#`
line in `master-review.md`. Its findings SHALL go back to the session, in any mode, and the task to `IN_PROGRESS`,
until the round ceiling stops it; a finding is the same by file, anchor and kind (`MasterDecisions`).
#### Scenario: Only advice
- **WHEN** findings are only unguarded, noise or an unproven premise **THEN** the round is ready
#### Scenario: A bug test red for another reason
- **WHEN** a bug fix's test fails before the fix, but not with the signal the report names **THEN** it is wrong, not ready
#### Scenario: A round is not ready
- **WHEN** a plan or round has a blocking, wrong or unproven finding
- **THEN** the fix is read anew; one with an earlier round's file, anchor and kind goes back `[repeat]`, reworded or not
- **AND** a round of only repeats is a round like any, toward the ceiling that stops the task for you, never a question
- **AND** a verdict `ready` beside findings counts as not ready
- **AND** the session fixes every instance its diff holds of a finding's pattern, not only the one cited
#### Scenario: A skipped check or an unasked removal
- **WHEN** a round skipped the acceptance check
- **THEN** it is not ready, or a question where it cannot be
- **WHEN** it removes an endpoint or version unasked
- **THEN** it is a question, not a verdict
#### Scenario: A side change
- **WHEN** a fix in a file ABC-42 changes is named on a `side-change:` line of `task_notes.md` **THEN** it is no `unasked scope`
- **WHEN** one is unnamed, or elsewhere and fixing no gap stopping the build or checks **THEN** it is `unasked scope`
