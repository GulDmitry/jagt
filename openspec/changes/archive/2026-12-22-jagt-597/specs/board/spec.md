## MODIFIED Requirements

### Requirement: Every log view lists newest first
The Master's and every role's log, the session log and the `tail` report SHALL render through one `LogLines` component.
One block per entry, newest on top, a 6px gap; time (`HH:MM:SS` UTC) and INFO level `--muted`, WARN and ERROR `--danger`, message `--text`.
The legend has a row for the muted time and one for a danger entry. The session tab's `.screen` stays in terminal order.
#### Scenario: A log
- **WHEN** a human opens the Master's log with a refusal, a move and a note; **THEN** newest on top, a gap between, refusal `--danger`, times muted
- **WHEN** entries arrive while the human has scrolled down; **THEN** the entries being read stay in view
- **WHEN** a press on ABC-42 (`p3`) answers; **THEN** its toast and log row link `p3 ABC-42` to it in a new tab; a global command's row has none
