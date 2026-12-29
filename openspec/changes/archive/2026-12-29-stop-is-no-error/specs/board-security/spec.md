## ADDED Requirements

### Requirement: A request cut by jagt's own stop is no failure
A board request whose command jagt killed because jagt is stopping SHALL answer 503
and log one INFO line `request cut by stop` with `url`, no stack trace.
Every other failure keeps its level.
#### Scenario: A request cut by jagt's own stop
- **WHEN** the human stops jagt while `/api/tasks` runs a command
- **THEN** the request answers 503 and one INFO `request cut by stop` names its `url`; no ERROR and no trace is logged
