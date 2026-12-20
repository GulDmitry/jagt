## MODIFIED Requirements

### Requirement: A verdict rests on proof
The Master SHALL read `task_request.md` first and the ticket beside it, and the diff, or a `PLAN_PENDING` task's `plan.md` in one read
(`MasterPanel.plan`). A document the request names as source of truth SHALL be the yardstick; a request and a ticket that conflict SHALL be a question for the human.
It SHALL prove each premise by a run, never from the author; an unread ticket proves nothing.
#### Scenario: An unprovable finding
- **WHEN** it cannot prove one
- **THEN** it asks the session to `show:` it, settling nothing
#### Scenario: The session disputes a finding
- **WHEN** it disagrees
- **THEN** it writes `disputed:` with evidence in `task_notes.md`; proven, it reopens even a settled decision
#### Scenario: A ticket and a request both exist
- **WHEN** ABC-42 has a ticket and a `task_request.md`
- **THEN** the plan and diff reviews quote both, the request first
#### Scenario: The request names a source-of-truth document
- **WHEN** `task_request.md` names `docs/v3.md` as the source of truth
- **THEN** `plan.md` links each criterion to a section of it, and a dropped criterion is one that document holds
#### Scenario: A review meets a spec point
- **WHEN** a review needs a point of the named document
- **THEN** it reads the document's entry file and only the linked sections, never the whole document
#### Scenario: The request and the ticket conflict
- **WHEN** the request asks what the ticket forbids
- **THEN** the verdict is a question for the human
