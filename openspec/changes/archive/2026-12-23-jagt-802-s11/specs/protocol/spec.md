## MODIFIED Requirements

### Requirement: The shape and the tool are declared once
`protocol/Schema` SHALL render what a caller is given out of the fields a message declares. An enum comes from
whatever enumerates it (`ReportLandings.reportable`), never a list beside it. `McpToolRegistry` has one way to declare a
tool, taking a message class and its schema rendered for the caller, so a tool skipping validation does not compile.
The report tool's `status` and `outcome` choices SHALL be the replies the caller's open step takes (`AllowedReplies`),
narrowed from the declared choices (`Schema.narrowing`), never widened; a caller with no open step, or the Master, gets them all.

#### Scenario: A status is added
- **WHEN** a session may report a new status **THEN** the schema offers it with no other edit

#### Scenario: The open step takes few replies
- **WHEN** a session lists tools while its step takes only `IN_PROGRESS` with `progress`
- **THEN** `update_agent_status` offers `IN_PROGRESS` and the outcomes `progress` and `no_plan`; the Master's list offers every status
