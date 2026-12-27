## MODIFIED Requirements

### Requirement: Every other call is charged under its own kind
Each assistant call outside the Master's SHALL be metered and logged under its own kind:
`TICKET_READ`, `TICKET_TEXT`, `MR_READ`, `COMMAND_MAP`, `INTAKE`, `ROUTE`, `ACCEPTANCE_CHECK`,
`BRANCH_NAME`, `TRACKER_WRITE`, `CUSTOM_JOB`, `REFINE_CHANGE` or `CHANNEL_DELIVERY`.
#### Scenario: A custom job is run
- **WHEN** a custom job runs **THEN** its call is charged and logged as `CUSTOM_JOB`
#### Scenario: A model channel delivers
- **WHEN** a `model` channel makes its delivery **THEN** its call is charged and logged as `CHANNEL_DELIVERY`
