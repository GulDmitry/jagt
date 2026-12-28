## MODIFIED Requirements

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
