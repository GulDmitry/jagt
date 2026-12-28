## ADDED Requirements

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
