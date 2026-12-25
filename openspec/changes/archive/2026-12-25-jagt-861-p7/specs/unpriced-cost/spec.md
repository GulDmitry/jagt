## ADDED Requirements

### Requirement: Every other call is charged under its own kind
Each assistant call outside the Master's SHALL be metered and logged under its own kind:
`TICKET_READ`, `TICKET_TEXT`, `MR_READ`, `COMMAND_MAP`, `INTAKE`, `ROUTE`, `ACCEPTANCE_CHECK`,
`BRANCH_NAME`, `TRACKER_WRITE`, `CUSTOM_JOB` or `REFINE_CHANGE`.
#### Scenario: A custom job is run
- **WHEN** a custom job runs **THEN** its call is charged and logged as `CUSTOM_JOB`
