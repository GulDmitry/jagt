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
