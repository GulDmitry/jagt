## ADDED Requirements

### Requirement: An outside contributor works only on an issue they hold
An outside contributor SHALL work only on a `help wanted` issue assigned to them. `take.yml` SHALL assign a `/take` commenter only to an unassigned issue and SHALL comment the holder. `/drop` SHALL unassign the commenter ([decision 0286](../../../../../../docs/decisions/0286-outside-work-comes-through-a-taken-issue.md)).
#### Scenario: A free issue is taken
- **WHEN** a commenter writes `/take` on a `help wanted` issue with no assignee
- **THEN** the commenter is assigned, and the issue gains a comment `Held by <login>. /drop releases it.` (`take.yml`, job `take`)
#### Scenario: A taken issue is refused
- **WHEN** a commenter writes `/take` on a `help wanted` issue that has an assignee
- **THEN** the issue gains the comment `Already taken. Pick an issue with no assignee.` and its assignee is unchanged
#### Scenario: The holder drops the issue
- **WHEN** the assignee writes `/drop` on the issue
- **THEN** the assignee is unassigned (`take.yml`, job `drop`)

## REMOVED Requirements

### Requirement: Identity is a password hash or an issuer
**Reason**: the requirement belongs to the board's login, beside its other security requirements.
**Migration**: it moves unchanged to `board-security`, as "Identity is a password hash or an issuer".

### Requirement: Headers, cookies and transport are set for a hostile network
**Reason**: the requirement belongs to the board's headers, beside its Content-Security-Policy requirement.
**Migration**: it moves unchanged to `board-security`, as "Headers, cookies and transport are set for a hostile network".

### Requirement: Management is exposed as little as possible
**Reason**: the requirement belongs to the board's metrics and build info, beside their requirement.
**Migration**: it moves unchanged to `board-security`, as "Management is exposed as little as possible".
