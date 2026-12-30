## MODIFIED Requirements

### Requirement: Acceptance checks a deployed change against its ticket
Where the role is enabled, one headless run SHALL check each criterion of the ticket on the environment, read-only, on the
folder's `model`. It answers one row per criterion (met, not met or unprovable), written to `acceptance-report.md`.
A `question` SHALL stand only behind an unprovable row. The run is told the deploy was pushed at a sha, never that it landed.
An answer with fewer rows than the ticket has criteria, or a row naming a range, SHALL be refused and asked again.
#### Scenario: Every row met
- **WHEN** ABC-42 is DEPLOYED and each target's pipeline is green **THEN** acceptance runs once on the tip's sha; all rows met passes it, no question
#### Scenario: A host that reports no deploy job
- **WHEN** acceptance runs on ABC-42 and the host reports no deploy job **THEN** the run proves landing itself, told only that the deploy was pushed
#### Scenario: Fewer rows than criteria
- **WHEN** ABC-42 lists 32 criteria and the answer has 2 rows, one `Criteria 1-32` **THEN** it is refused and asked again
#### Scenario: A page and a login
- **WHEN** the diff adds route `reports` under base href `/portal/`, and a role is reached by switching
- **THEN** acceptance opens `/portal/reports` and signs in by the switch

### Requirement: What a check found goes where it is owed
A row not met SHALL go to the session as an `acceptance-round` (`Step.ACCEPTANCE_ROUND`), the task `IN_PROGRESS`.
Its origin is `acceptance`, an unattended move toward `loopBreaker`, with the checker's role id as `role`; none reads `acceptance`.
A row unprovable, or a verdict with no row, is a question to you. A failed run stops the task for you (`ACCEPTANCE_FAILED`)
and its lift runs the check once more. A verdict on a sha that is no longer the deploy's tip is dropped.
#### Scenario: A row not met
- **WHEN** acceptance finds a row not met **THEN** the session receives the rows as an `acceptance-round`
#### Scenario: A second checker's row not met
- **WHEN** audit, a second checker, finds a row not met **THEN** the round is `by: audit`, labelled `audit`; a case `by: acceptance` does not send it
#### Scenario: A verdict on a sha off the deploy branch
- **WHEN** the checked sha is no longer the tip when the verdict arrives **THEN** it is dropped and changes nothing on the card
