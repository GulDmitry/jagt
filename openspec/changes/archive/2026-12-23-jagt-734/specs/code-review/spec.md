## MODIFIED Requirements
### Requirement: The code reviewer reads a request's change once per head
The code reviewer SHALL read the diff, tests and description of a request no task holds once per new head. The role is on by default.
It SHALL be a job with no region: it opens no task and moves none. The board shows only its log chip. Its review SHALL gate no move.
A request by the acting account itself SHALL be skipped. Design: [`roles/code-reviewer/design.md`](../../../roles/code-reviewer/design.md).
#### Scenario: A jagt task's request gets a new head
- **WHEN** ABC-42's request gets a new head
- **THEN** nothing is posted on it: its tree was read before the push, as C3 says
#### Scenario: A request no task holds, or of the acting account
- **WHEN** the host names a request no task holds
- **THEN** one ledger row is written and no task opens
- **WHEN** the acting account itself authored the request **THEN** it is skipped
#### Scenario: The role is off or the host is none
- **WHEN** `roles.code-reviewer.enabled` is `false` or the code host is none
- **THEN** nothing is listed, read or posted, and no failure is shown
