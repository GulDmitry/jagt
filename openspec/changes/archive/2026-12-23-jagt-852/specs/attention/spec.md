## MODIFIED Requirements
### Requirement: Silence is read by the watchdog and recorded by the reducer
Each tick `WatchdogService` SHALL emit one `SessionSign.Read` per open task: its window's process (running, a dead shell, missing), print, log (named
by its session, on the record) and the threshold; a window it cannot list emits nothing. A window whose exit cannot be captured carries no words,
and one WARN line `exit tail unread` names the cause.
#### Scenario: The window shows the process
- **WHEN** nothing moved for the threshold and the window runs its agent **THEN** quiet, "no sign of life, process running": still yours to look at
- **WHEN** the window holds no agent process, at any open status, `NEW` included (`Error: Invalid MCP configuration`)
- **THEN** within seconds the session is gone, its card line `NEEDS YOU: session silent: <cause>`, its last lines the cause (`WatchdogServiceTest`)
- **WHEN** a ship, the alive stop or the restart ask cannot list the windows **THEN** ship refuses naming the read; the stop stands
#### Scenario: The exit cannot be captured
- **WHEN** the window holds no agent process and its exit cannot be captured **THEN** the read carries no words and the session is still gone
