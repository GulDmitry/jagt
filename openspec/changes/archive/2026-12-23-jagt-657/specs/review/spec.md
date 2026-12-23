## MODIFIED Requirements

### Requirement: One sweep per task
`ReviewSweepService` SHALL guard one review sweep per task at a time, ticks queueing in `Jobs`.
A sweep SHALL read every open request a task holds, a merged one never again. A repository without one SHALL hold the sweep pending only while it holds a
change: a commit its target lacks or a changed tracked file, an untracked file alone being the session's own.
A repository git cannot answer for SHALL make the sweep unreadable, naming it and the cause, until git answers.
#### Scenario: Tick during a sweep
- **WHEN** a tick meets a running sweep
- **THEN** it queues
#### Scenario: The primary repository holds no change
- **WHEN** ABC-42's primary `api` has no request and holds only an untracked note, and `web`'s request has an open thread
- **THEN** the sweep reads `web`'s request and relays its thread
#### Scenario: A change with no request, or git cannot answer
- **WHEN** `api` has no request and a commit its target lacks
- **THEN** the sweep says `no request in api — ship again` and reads no request
- **WHEN** git cannot say whether `api` holds a change
- **THEN** the sweep is unreadable, names `api` and the cause, and the next sweep asks git again
