## MODIFIED Requirements

### Requirement: A verdict rests on proof
The Master SHALL read the ticket (else `task_request.md`) and the diff, or a `PLAN_PENDING` task's `plan.md` in one read
(`MasterPanel.plan`). It SHALL prove each premise by a run, never from the author; an unread ticket proves nothing.
A diff under 100000 characters SHALL be quoted whole. Past it, each repository gives totals, whole file diffs in path order, `omitted:`.
#### Scenario: An unprovable finding
- **WHEN** it cannot prove one
- **THEN** it asks the session to `show:` it, settling nothing
#### Scenario: The session disputes a finding
- **WHEN** it disagrees
- **THEN** it writes `disputed:` with evidence in `task_notes.md`; proven, it reopens even a settled decision
#### Scenario: The diff is past the cap
- **WHEN** ABC-42's diff passes it **THEN** git is read only to it, and the quote names the files and lines it leaves out


### Requirement: A base-only move keeps the verdict
`MasterPanel.review` SHALL keep the last verdict, not ready too, while the hand-back keeps the inputs it read: own diff
identifier (`DiffReads.ownDiffId`), report kind, a digest of human lines, notes and probes, and the ticket's digest, no input while unread.
It answers the hand-back in front; a question, an unread round or an untracked file is never kept.
#### Scenario: An unchanged hand-back is not reviewed twice
- **WHEN** ABC-42 is rebased onto a moved base, hands back `no_changes` again, or follows a restart, over the same inputs
- **THEN** no role reads it; the last verdict stands, and none reads a hand-back whose pre-ship read is pending
#### Scenario: A reply or a change of its own
- **WHEN** ABC-42 is handed back with a change of its own, a new report kind, human line, note or ticket text **THEN** each role reads it again

### Requirement: A task's work stays in the task
Work a task needs SHALL be done in it, on its own branch, and the Master SHALL open no task: work its answer names as a
new task opens nothing, the session told only you open a task. A repository the task lacks is asked for and attached,
never opened as a task: [repo-attach](../repo-attach/spec.md#requirement-a-running-task-gains-a-repository).
#### Scenario: The Master's answer holds a `do` line
- **WHEN** in `act` it answers a session naming `do proj drop the old keys` as a new task **THEN** no task opens; the session does it itself

### Requirement: A disagreement offers a lesson, never applies one
The `master` report SHALL offer a `master-lesson` run for the latest task you reverted after a pass or deployed after
a fail (`MasterRecord`); it changes no brief.
#### Scenario: You reverted what it passed
- **WHEN** ABC-42 passed and you reverted it **THEN** `master` shows a `lesson:` line: what to paste into `/master-lesson`
