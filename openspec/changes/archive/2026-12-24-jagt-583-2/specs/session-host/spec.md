## ADDED Requirements

### Requirement: A herdr task's state reaches the sidebar
`YourMoveJob` SHALL, on each tick, report each task's status label and its owner to the task's window (`reportTaskState`).
herdr's host SHALL send them as the pane tokens `jagt_status` and `jagt_move`; a row of `[ui.sidebar.agents]` in the shipped config SHALL show
`$jagt_status` and `$jagt_move`. A task with no window shows nothing; a report herdr refuses SHALL log `task state report failed` and decide nothing.
#### Scenario: A task's state is reported
- **WHEN** ABC-1 runs in a herdr window and its status label reads `In progress` with the agent to move
- **THEN** its pane holds `jagt_status` `In progress` and `jagt_move` `agent`

#### Scenario: A task has no window
- **WHEN** ABC-1 has no herdr window and the job reports its state
- **THEN** nothing is sent and nothing is logged

#### Scenario: herdr refuses a state report
- **WHEN** herdr refuses the call carrying ABC-1's state
- **THEN** `task state report failed` is logged with the cause and ABC-1 runs on

#### Scenario: The shipped config names the tokens
- **WHEN** jagt writes the config it ships
- **THEN** a row of `[ui.sidebar.agents]` holds `$jagt_status` and `$jagt_move`
