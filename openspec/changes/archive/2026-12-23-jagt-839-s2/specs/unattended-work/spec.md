## MODIFIED Requirements

### Requirement: Three jobs read the tracker
Each job SHALL do its one thing unasked: `ticket-prefetch` reads each working task's ticket once per IN_PROGRESS stint, kept beside `state.json`
and booked as `TICKET_TEXT`; `intake`, with `tracker.mode` `take` or `both`, starts a task on every item ready for one, none while
`tracker.intake.maxYours` open tasks are the human's move; `ticket-close`, with `close` or `both`, closes a task whose item reached `doneStatus`.

#### Scenario: Intake waits on the human's reviews
- **WHEN** `tracker.intake.maxYours` is 3 and three open tasks are the human's move
- **THEN** the next poll starts no item and you are told once that intake waits on your reviews
- **WHEN** one of those three tasks leaves the human's move
- **THEN** the next poll starts ready items again, and the pause notice is not repeated
- **WHEN** `tracker.intake.maxYours` is unset **THEN** intake starts every ready item up to `maxTasks`

#### Scenario: What the tracker jobs do
- **WHEN** nothing routes ABC-42, and a later label names its project
- **THEN** each poll tries ABC-42 again; you are told once, a restart included, that intake cannot start it; the poll after the label starts it
- **WHEN** an item reaches `doneStatus` under `tracker.mode: close`
- **THEN** `ticket-close` closes its task
- **WHEN** a name is read under `tracker.workflow` `jira` or `none`
- **THEN** `jira` takes `ABC-42`, `none` takes no name, and no read of an item is made for the rest
- **WHEN** `tracker.workflow` is `none` and a request is resumed on branch `ABC-42`
- **THEN** no tracker is asked about it
- **WHEN** a new stint begins for a task whose ticket was read
- **THEN** it is read again; its text replaces the kept one, none where the tracker's change fingerprint is unchanged
- **WHEN** a restart begins inside a stint **THEN** it reads none; a failed read waits for the next stint
