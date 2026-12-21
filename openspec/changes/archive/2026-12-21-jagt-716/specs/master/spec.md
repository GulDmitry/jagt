## MODIFIED Requirements

### Requirement: A verdict rests on proof
The Master SHALL read `task_request.md` first, the ticket beside it and the diff, or a `PLAN_PENDING` task's `plan.md` in one read
(`MasterPanel.plan`). The request's named source of truth SHALL be the yardstick; a request-ticket conflict is a question for the human.
It SHALL prove each premise by a run, never the author; an unread ticket proves nothing. A diff under 100000 characters SHALL be quoted whole.
Past it, each repository gives totals, whole file diffs in path order, `omitted:`.
#### Scenario: An unprovable finding
- **WHEN** it cannot prove one **THEN** it asks the session to `show:` it, settling nothing
#### Scenario: The session disputes a finding
- **WHEN** it disagrees **THEN** it writes `disputed:` with evidence in `task_notes.md`; proven, it reopens even a settled decision
#### Scenario: The diff is past the cap
- **WHEN** ABC-42's diff passes it **THEN** git is read only to it, and the quote names the files and lines it leaves out
#### Scenario: A round follows a reviewed round
- **WHEN** an earlier round's commit is still an ancestor of HEAD **THEN** it quotes the diff since it, capped, and the whole diff's per-repo stat
- **WHEN** ABC-42 has no earlier reviewed round, or a rebase or reset removed its commit **THEN** the whole diff is quoted
- **AND** each reviewed round keeps its per-repo commit in `master-rounds.json`; the review key still digests the whole diff
#### Scenario: A ticket and a request both exist
- **WHEN** ABC-42 has a ticket and a `task_request.md` **THEN** the plan and diff reviews quote both, the request first
#### Scenario: The request names a source-of-truth document
- **WHEN** `task_request.md` names `docs/v3.md` as the source of truth
- **THEN** `plan.md` links each criterion to a section of it, and a dropped criterion is one that document holds
#### Scenario: A review meets a spec point
- **WHEN** a review needs a point of the named document **THEN** it reads its entry file and only the linked sections, never the whole document
#### Scenario: The request and the ticket conflict
- **WHEN** the request asks what the ticket forbids **THEN** the verdict is a question for the human
