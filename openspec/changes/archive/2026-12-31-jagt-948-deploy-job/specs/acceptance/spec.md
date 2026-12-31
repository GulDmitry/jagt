## MODIFIED Requirements

### Requirement: Acceptance checks a deployed change against its ticket
Where the role is enabled, one headless run SHALL check each criterion of the ticket on the environment, read-only, on the folder's `model`, and answer one row per criterion (met, not met or unprovable) in `acceptance-report.md`. A `question` SHALL stand only behind an unprovable row.
The run is told the deploy was pushed at a sha, never that it landed, and the host's green deploy job. An answer with fewer rows than criteria, or a row naming a range, SHALL be refused and asked again.
#### Scenario: Every row met
- **WHEN** ABC-42 is DEPLOYED and each target's pipeline is green **THEN** acceptance runs once on the tip's sha; all rows met passes it, no question
#### Scenario: A host that reports no deploy job
- **WHEN** acceptance runs on ABC-42 and the host reports no deploy job **THEN** the run proves landing itself, told only that the deploy was pushed
#### Scenario: A deploy job in a later commit's child pipeline
- **WHEN** ABC-42's deploy job is green in a child pipeline of a later commit holding the sha **THEN** the brief names the job, its pipeline and that commit
#### Scenario: Fewer rows than criteria
- **WHEN** ABC-42 lists 32 criteria and the answer has 2 rows, one `Criteria 1-32` **THEN** it is refused and asked again
#### Scenario: A page and a login
- **WHEN** the diff adds route `reports` under base href `/portal/`, and a role is reached by switching **THEN** acceptance opens `/portal/reports` and signs in by the switch
