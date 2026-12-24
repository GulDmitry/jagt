## MODIFIED Requirements

### Requirement: Acceptance checks a deployed change against its ticket
Where the role is enabled, one headless run SHALL check each criterion of the ticket on the environment, read-only, on the
folder's `model`. It answers one row per criterion (met, not met or unprovable), written to `acceptance-report.md`.
A `question` SHALL stand only behind an unprovable row. The run is told the deploy was pushed at a sha, never that it landed.

#### Scenario: Every row met
- **WHEN** ABC-42 is DEPLOYED and each target's pipeline is green **THEN** acceptance runs once on the tip's sha; all rows met records it passed

#### Scenario: A host that reports no deploy job
- **WHEN** acceptance runs on ABC-42 and the host reports no deploy job
- **THEN** the run is told the deploy was pushed at the sha, not that it is deployed, and proves landing itself

#### Scenario: A row proved
- **WHEN** every row is met or not met **THEN** the answer carries no question

### Requirement: An acceptance verdict is a label on the deploy's sha
Acceptance SHALL be a label, never a status: a passed verdict never rewrites the card's status. Every verdict SHALL carry
the sha it checked and the environment it read. Spend is metered as `acceptance check`.

#### Scenario: A later deploy
- **WHEN** ABC-42 is deployed again **THEN** the card shows no acceptance result until the new tip is checked
