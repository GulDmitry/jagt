# debug-reads Specification

## Purpose
Holds how a running jagt is read from outside and never changed; read it before adding a debug read or widening one.

## Requirements

### Requirement: A running jagt is read, never changed, through its own door
`read_record` (`backend-log`, `master-log`, `stops`, `stops-reviewed`, `threads`) and `read_transcript`
(a task's conversation, newest `maxChars`) SHALL be `Audience.ROOT`, `Effect.REPORTS`; `GET /api/debug/records/{record}` and
`GET /api/debug/transcript` answer at `/api`. `list_tasks` and `GET /state` read state and reports.
`threads` is each live thread's name, state, lock and stack from the JVM.
A read SHALL change no state, file or session; a reader gone mid-response logs at most DEBUG.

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

### Requirement: A debug read stays within its bounds
`read_record` SHALL read 1 to 1000 `lines` of a known record, 200 where `lines` is left out; `threads` ignores `lines`.
`read_transcript` SHALL keep 1 to 100000 `maxChars`, 16000 where left out, and read the newest log from its end, no further than 4 MiB back.
A value outside, or an unknown record, SHALL be refused naming its field, and nothing is read.
#### Scenario: A read outside its bounds
- **WHEN** `read_record` asks for 0 or 1001 `lines`, or for a record that is none of the five, or `read_transcript` for 0 or 100001 `maxChars`
- **THEN** it is refused naming `lines`, `record` or `maxChars`
#### Scenario: A bound left out
- **WHEN** `read_record` leaves `lines` out, or `read_transcript` leaves `maxChars` out
- **THEN** it returns the last 200 lines, or the newest 16000 characters
#### Scenario: A log larger than the ceiling
- **WHEN** the newest session log holds more than 4 MiB after a prompt
- **THEN** `read_transcript` answers from the last 4 MiB and the heap holds no whole file

### Requirement: A task's screen is read, never typed into
`read_screen` SHALL be `Audience.ROOT` and `Effect.REPORTS`; `GET /api/debug/screen` answers the same read under `/api`.
It SHALL show the last 1 to 1000 `lines` of the task's terminal, 50 where left out, colour codes removed, and send no key.
A value outside SHALL be refused naming `lines`, and nothing is read.
#### Scenario: A screen
- **WHEN** a CLI with the Master token calls `read_screen` for ABC-42
- **THEN** it receives the pane's last lines and no key reaches the session
#### Scenario: A sub-agent reads a screen
- **WHEN** a sub-agent calls `read_screen`
- **THEN** it is refused as `permission`
#### Scenario: A task without a screen
- **WHEN** ABC-42 has no window and `read_screen` asks for it
- **THEN** it says ABC-42 has no screen and changes nothing
#### Scenario: A screen read outside its bounds
- **WHEN** `read_screen` asks for 0 or 1001 `lines`
- **THEN** it is refused naming `lines`

### Requirement: A refused call of a read is counted on its task
Each call the read gate refuses SHALL add one to the `read gate` refusal count of the task its read was for.
The count lives and ends with that task; every refusal path of a run's calls counts.
#### Scenario: Calls outside the worktrees are refused
- **WHEN** the Master reading for ABC-42 is refused two calls; **THEN** ABC-42's `read gate` refusals are 2, whatever the read answered

### Requirement: The task listing ends with the lost reaches and the tasks each holds
`list_tasks` SHALL end with one line per lost reach, as the head mark's hover lists it. The line SHALL give project, seam,
host, need, cause, fix, the credential's environment variable and the ids of the tasks it holds. It SHALL add no line while
no reach stands lost.
#### Scenario: Two reaches stand, one holds a task
- **WHEN** a needed code-host reach of project `app` and an optional tracker reach stand, and ABC-42 lives on that host
- **THEN** the listing ends with both rows, `holds=ABC-42` on the code host's and `holds=-` on the tracker's

### Requirement: A debug answer is capped in characters
A `read_record` answer SHALL hold at most 200000 characters and a `read_screen` answer at most 100000.
Past its cap, the newest are kept and the first line names the count left out.
The `threads` answer SHALL keep its first 200000 characters and name the count after them.
`list_tasks` SHALL cut a task's title at 200 characters and its message at 500, naming the count cut.
#### Scenario: An answer past its cap
- **WHEN** a `read_record` or `read_screen` answer is longer than its cap
- **THEN** it ends with the newest characters up to the cap, and its first line names how many earlier characters it left out
#### Scenario: A message past its cap
- **WHEN** a task's message holds 507 characters
- **THEN** `list_tasks` shows its first 500 and "… 7 more characters"

### Requirement: A round brief quotes the newest lines of a failing check
A review round's brief SHALL quote at most the newest 100 lines of a failing check, and count the earlier lines left out.
#### Scenario: A failing check's log is longer than its cap
- **WHEN** a check's failure text holds 101 lines
- **THEN** the brief's checks section starts with "… 1 earlier lines" and holds the newest 100

### Requirement: A record file is parsed again only after it changed
`finished.jsonl` and `usage-by-day.jsonl` SHALL be parsed once.
They SHALL be parsed again only when their size or modification time changed since jagt last read or wrote them.
#### Scenario: The finished log is read twice unchanged
- **WHEN** the finished-task list is read twice and the file did not change between the reads
- **THEN** the second read does not parse the file
#### Scenario: The usage ledger meets an edit
- **WHEN** another writer changes `usage-by-day.jsonl` between two metered calls
- **THEN** the second call folds the edited file

### Requirement: A marker file is read by its tail
The Master's strike file, intake's turned-away keys and a checker's verdicts SHALL be read from their last 64 KiB, whole lines only.
A line older than that window is forgotten: its key is told again, its verdict is made again.
A checker SHALL write a task's verdict after every other, so the window holds the newest.
#### Scenario: A turned-away key older than the window
- **WHEN** intake restarts over a turned-away file longer than 64 KiB whose first key lies outside the window
- **THEN** it tells that key again and none inside the window
#### Scenario: A verdict older than the window
- **WHEN** a checker reads a verdict file longer than 64 KiB whose first task lies outside the window
- **THEN** it holds no verdict for that task and holds the one in the window

### Requirement: A project list in a prompt is capped
The routing prompt and the briefing SHALL cut each project's description at 300 characters and name the count cut.
The briefing SHALL list at most 50 other projects and name how many it left out.
The routing prompt SHALL list every project key, so the router can still choose any.
#### Scenario: A description past its cap
- **WHEN** a project's description holds 400 characters
- **THEN** the prompt shows its first 300 and "… 100 more characters"
#### Scenario: More other projects than the cap
- **WHEN** 52 other projects are configured
- **THEN** the briefing lists 50 and ends the list with "… 2 more projects"

### Requirement: A request's threads are read through every page up to a ceiling
jagt SHALL read a request's review threads or discussions page by page, 100 at a time, up to 50 pages.
Where a host still holds more after 50 pages, jagt SHALL log a WARN.
The WARN SHALL name the request and the cause, and say that the thread count is a floor.
#### Scenario: A request holds more than 100 threads on GitHub
- **WHEN** the first page of review threads names a next cursor
- **THEN** jagt reads the next page with that cursor and counts the unresolved threads of both pages
#### Scenario: A request holds more threads than the pages read
- **WHEN** the 50th page of discussions is full
- **THEN** jagt logs a WARN that the thread count is a floor and answers with the 50 pages read
