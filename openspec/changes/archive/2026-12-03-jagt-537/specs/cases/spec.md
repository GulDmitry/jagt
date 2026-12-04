## MODIFIED Requirements

### Requirement: A step the Master relays follows its session case
A step the Master relays SHALL take its statuses from its session case `by: master` alone.
A step your verb relays SHALL be one a case `by: human` sends at the task's status.
#### Scenario: A step the Master relays
- **WHEN** your `roles/session/cases.md` sends `answered` by master at IN_PROGRESS and ABC-42 is IN_PROGRESS
- **THEN** the Master's answer reaches the session, whatever the Master's `cases.md` holds
#### Scenario: Your trust while a plan waits
- **WHEN** ABC-42 stands at PLAN_PENDING asking about its changed git config and you press `trust`
- **THEN** the session is told as `plan-answered`, and ABC-42 does not stop
