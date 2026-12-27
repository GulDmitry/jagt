# shutdown Specification

## Purpose
Holds what a stop of jagt leaves for the next start; read it before changing how jagt ends its sessions on stop.

## Requirements

### Requirement: Stopping jagt ends its sessions as gone
Stopping jagt (SIGTERM) SHALL stop taking requests, finish those running and exit,
each shutdown phase bounded at 20 s (`spring.lifecycle.timeout-per-shutdown-phase`).
With `onStop: end` it SHALL record every live session as gone in `state.json` and close its windows; the next
start SHALL find those tasks without a session, and a session started on one reads `task_notes.md` and
`task_context.md` first. With `onStop: keep`, the default, sessions SHALL outlive the stop.

#### Scenario: jagt is stopped with two sessions working and onStop end
- **WHEN** jagt with `onStop: end` receives SIGTERM with two sessions working
- **THEN** `state.json` holds both tasks with their sessions gone, their windows are closed and jagt exits
- **WHEN** jagt starts again on that state
- **THEN** both tasks show no session, and a session started on one reads its notes and context first

#### Scenario: a desktop restart keeps the sessions
- **WHEN** jagt with `onStop` unset is stopped with a session working
- **THEN** the session's window stays open and `state.json` still holds it working

### Requirement: A start during the stop leaves no session running
With `onStop: end` jagt SHALL record and close sessions only after the web server stopped taking requests.
#### Scenario: a start request arrives while jagt stops
- **WHEN** jagt with `onStop: end` receives SIGTERM and a start request is still being served
- **THEN** that session is also recorded as gone and its window closed before jagt exits

### Requirement: A stop leaves the time jagt was down
Each start's first alive stamp SHALL append the stretch since the previous process's last stamp to `downtimes` (`AliveStamp`).
A later stamp more than five stamp intervals after the one before SHALL append that gap too.
`waitReport`, a session's silence and a deploy conflict's stall SHALL leave each stretch out of the span they measure (`DowntimeRecord`).
`waitReport` SHALL print each stretch with the task's restarts and fresh starts.
#### Scenario: jagt starts after a stop
- **WHEN** jagt starts and the previous process left a last alive stamp **THEN** `downtimes` gains one line: that time and now, in epoch millis
- **WHEN** jagt starts with no stamp **THEN** `downtimes` gains no line
#### Scenario: The machine sleeps while jagt runs
- **WHEN** an alive stamp comes two hours after the previous one **THEN** `downtimes` gains one line: the previous stamp and now
- **WHEN** an alive stamp comes one interval after the previous one **THEN** `downtimes` gains no line
- **WHEN** the machine sleeps two hours while ABC-42's session works **THEN** no silence is read for the slept time
- **WHEN** a clock is read after a wake, before the next stamp **THEN** the gap since the last stamp counts as downtime
- **WHEN** the machine sleeps while ABC-42's deploy conflict waits **THEN** the slept time does not count toward `conflictStallMinutes`
#### Scenario: A wait spans a stop
- **WHEN** ABC-42 waits on the human across a stop of 1 h **THEN** its wait counts 1 h less, and the report names 1 restart

### Requirement: A start the server never finished is kept
A start SHALL be recorded, with its request, in `pending-starts.json` beside `state.json` before its first read or cut.
The record SHALL end once the task's state is written, and on every refusal.
A held start's late run is the exception: its record SHALL stay as an interrupted start naming the cause.
A record that cannot be read SHALL never be written over.
A restart SHALL keep each leftover and log it once, on the first read of the record.
#### Scenario: The server stops while the ticket is read
- **WHEN** jagt restarts after `do ABC-42 tighten the parser` was cut short at the ticket read
- **THEN** no task exists, the record holds `ABC-42` and the words, and the head shows one mark with them in its hover
- **WHEN** a start of your own words is cut short before its branch is named
- **THEN** its record holds the words under a generated key
#### Scenario: A restart logs each leftover
- **WHEN** jagt restarts with a leftover record **THEN** it logs `task start interrupted` with `key` and `cause` once, and keeps the record
#### Scenario: Resume or discard
- **WHEN** you run `resume ABC-42`, or `resume ABC-42 discard`
- **THEN** the start runs again from the saved words, or the record is deleted; either way the mark ends
- **WHEN** a task with the key of a leftover record exists **THEN** the record ends; no task status exists for it
#### Scenario: A held start comes to nothing
- **WHEN** a start held for memory is refused, or throws, at its late run
- **THEN** its record stays as an interrupted start, the head's mark naming the cause beside the words
- **AND** no human is there to read the refusal
#### Scenario: A record that cannot be read
- **WHEN** `pending-starts.json` holds text no reader accepts and a start begins
- **THEN** a start that needs the write is refused, and the file is unchanged

### Requirement: A held start that faults leaves the next its turn
A held start whose late run throws, or whose record cannot be written, SHALL NOT keep a later held start from running.
The run SHALL go on with the next start; it runs at most one start, and the job reports the first fault where none ran.
#### Scenario: The oldest held start faults
- **WHEN** two starts wait for memory, room fits one, and the oldest throws or its record cannot be written
- **THEN** the next start runs in the same run
- **WHEN** every waiting start faults **THEN** the job reports the first fault

### Requirement: A discard answers whether its record changed
`resume <key> discard` SHALL answer `start <key> discarded` once the record is written without the start.
Where the record cannot be written it SHALL answer `start <key> not discarded: <cause>`, and the start stays.
#### Scenario: The record cannot be written
- **WHEN** you run `resume ABC-42 discard` and `pending-starts.json` cannot be written
- **THEN** the answer reads `start ABC-42 not discarded: <cause>` and the mark stays
#### Scenario: A held start cannot be kept
- **WHEN** a held start is refused at its late run and its interrupted record cannot be written
- **THEN** the job fails naming the cause of the write, and the start stays held
