## MODIFIED Requirements

### Requirement: Field and consistency rules share one report
Field rules SHALL catch a value out of its enum, a missing required field, a link nobody can open, a question with no
message. Consistency rules catch two fields that cannot both hold: `reviewRequests` beside `reviewRequestUrl`,
CI_POLLING with no request (jagt's own where `ship.by` is `jagt`), a request filed under a project the task does not have.
#### Scenario: CI_POLLING without a request, a question without a message
- **WHEN** a message reports CI_POLLING without one, or `outcome=question` with no message
- **THEN** it is refused, naming `reviewRequestUrl` or `message`, and nothing reaches the board or the Master
- **WHEN** a CI_POLLING report links only requests outside the repository's remote
- **THEN** the task stays at the status it holds, and a status that may not be reported again refuses the report
- **WHEN** a project ships by jagt and its CI_POLLING report carries no request **THEN** it is accepted: jagt opens the request and links it
