## ADDED Requirements

### Requirement: The task listing ends with the lost reaches and the tasks each holds
`list_tasks` SHALL end with one line per lost reach, as the head mark's hover lists it. The line SHALL give project, seam,
host, need, cause, fix, the credential's environment variable and the ids of the tasks it holds. It SHALL add no line while
no reach stands lost.
#### Scenario: Two reaches stand, one holds a task
- **WHEN** a needed code-host reach of project `app` and an optional tracker reach stand, and ABC-42 lives on that host
- **THEN** the listing ends with both rows, `holds=ABC-42` on the code host's and `holds=-` on the tracker's
