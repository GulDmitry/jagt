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
#### Scenario: A round follows a reviewed round
- **WHEN** an earlier round's commit is still an ancestor of HEAD **THEN** it quotes the diff since it, capped, and the whole diff's per-repo stat
- **WHEN** ABC-42 has no earlier reviewed round, or a rebase or reset removed its commit **THEN** the whole diff is quoted
- **AND** each reviewed round keeps its per-repo commit in `master-rounds.json`; the review key still digests the whole diff
