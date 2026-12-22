## MODIFIED Requirements

### Requirement: A running jagt is read, never changed, through its own door
`read_record` (`backend-log`, `master-log`, `stops`, `stops-reviewed`, `threads`) and `read_transcript`
(a task's conversation, newest `maxChars`) SHALL be `Audience.ROOT` and `Effect.REPORTS`; `GET /api/debug/records/{record}` and
`GET /api/debug/transcript` answer the same reads under `/api`. State and reports are read by `list_tasks` and `GET /state`.
`threads` is every live thread's name, state, lock and stack, read from the JVM.
A read SHALL change no state, file or session.
A reader that disconnects mid-response SHALL log at most DEBUG.

#### Scenario: A local CLI reads through a port-forward
- **WHEN** a CLI reaches `/mcp` through a port-forward with the Master token and calls `read_record` or `read_transcript`
- **THEN** it receives the tail of the record or the task's last words

#### Scenario: A thread dump
- **WHEN** a CLI asks `read_record` or `GET /api/debug/records/threads` for `threads`
- **THEN** it receives every live thread's name, state, lock and stack, and changes nothing

#### Scenario: No login, no token
- **WHEN** a debug read comes with no login on `/api`, or with no token and no worktree on `/mcp`
- **THEN** it is refused 401

#### Scenario: A sub-agent reads
- **WHEN** a sub-agent calls `read_record` or `read_transcript`
- **THEN** it is refused as `permission`

#### Scenario: A read changes nothing
- **WHEN** a debug read runs
- **THEN** `state.json`, the records and every session are as they were, and a record not yet written is not created

#### Scenario: Console logging
- **WHEN** `orchestrator.logging` is `console` and `read_record` asks for `backend-log` or `master-log`
- **THEN** it returns the lines stdout carried

#### Scenario: A role names its own log
- **WHEN** an installed role contributes a log file and `read_record` asks for the record it names
- **THEN** it returns that file's tail, and `surface` lists no role's record itself

#### Scenario: A reader gone mid-response
- **WHEN** the client disconnects while a read response is written
- **THEN** jagt logs no ERROR or WARN and answers nothing
