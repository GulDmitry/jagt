## ADDED Requirements

### Requirement: A stop leaves the time jagt was down
Each start SHALL append the stretch from the previous process's last alive stamp to now to `downtimes` beside the state file (`DowntimeLog`).
#### Scenario: jagt starts after a stop
- **WHEN** jagt starts and the previous process left a stamp of its last alive time **THEN** `downtimes` gains one line: that time and now, in epoch millis
- **WHEN** jagt starts with no stamp **THEN** `downtimes` gains no line
