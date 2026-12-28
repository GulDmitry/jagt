## MODIFIED Requirements

### Requirement: A stop leaves the time jagt was down
Each start's first alive stamp SHALL append the stretch since the previous process's last stamp to `downtimes` (`AliveStamp`).
`waitReport` SHALL leave each stretch out of the waits it overlaps and print it with the task's restarts and fresh starts.
#### Scenario: jagt starts after a stop
- **WHEN** jagt starts and the previous process left a last alive stamp **THEN** `downtimes` gains one line: that time and now, in epoch millis
- **WHEN** jagt starts with no stamp **THEN** `downtimes` gains no line
#### Scenario: A wait spans a stop
- **WHEN** ABC-42 waits on the human across a stop of 1 h **THEN** its wait counts 1 h less, and the report names 1 restart
