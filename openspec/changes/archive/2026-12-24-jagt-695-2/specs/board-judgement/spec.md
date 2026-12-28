## ADDED Requirements

### Requirement: A role's log filters by one text
The pane of every model role's log SHALL carry one text filter. It keeps the entries holding its text in any field, case apart,
a task id and its alias included. A log closed, or another role's opened, starts with a blank filter.
#### Scenario: The filter keeps the entries holding its text
- **WHEN** the human types `p3` in the Master's log filter **THEN** only the entries naming `p3` or its task id stand, newest first
- **WHEN** no entry holds the text **THEN** the log's empty line says so
- **WHEN** the human opens another role's log **THEN** its filter is blank
