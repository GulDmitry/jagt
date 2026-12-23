## MODIFIED Requirements
### Requirement: The outcome is a field
`update_agent_status` SHALL take `outcome` (`question` | `no_changes` | `progress`) and `reviewRequestUrl`, the brief ending
all three at REVIEW_PENDING. What a report means SHALL be the task's `task/turn/AgentReport`, never a marker read out of its
line; an outcome typed into the message is words. A `state.json` from before SHALL read it once from the line's marker.
Over uncommitted work `no_changes` SHALL become a round with a diff (`WorktreeChanges`, one `git status` per report).
#### Scenario: A marker typed into the message, a round clean or approved
- **WHEN** a session reports `outcome=question: which branch?` as its message and no `outcome` **THEN** the line reads as written, and nobody is asked
- **WHEN** jagt starts on a `state.json` whose line reads `awaiting: which database` **THEN** the card reads `NEEDS INPUT: which database`
- **WHEN** a round comes back clean, unapproved **THEN** REVIEWED, nothing asked of you
- **WHEN** an approval arrives **THEN** you are tapped, the one time: it is yours to deploy
- **WHEN** the agent says it changed nothing but files changed, or a commit its target lacks
- **THEN** not believed: the round has a diff, ship stays legal
### Requirement: One sweep per task
`ReviewSweepService` SHALL guard one review sweep per task at a time, ticks queueing in `Jobs`.
A sweep SHALL read every open request a task holds, a merged one never again.
A repository without one SHALL hold the sweep pending only while it holds a change:
a commit its target lacks or a changed tracked file, an untracked file alone being the session's own.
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
