## ADDED Requirements
### Requirement: A chart region needs a condition of its own
A condition that must hold across moves and needs its own exit SHALL become a region or state of the TaskChart (decision 0110).
A wrong edge between existing states SHALL be one edge row.
#### Scenario: A flag that outlives moves
- **WHEN** a defect is a condition surviving several moves and ending only on its own event
- **THEN** the fix adds a region or state with that exit
#### Scenario: A move landing on the wrong state
- **WHEN** a defect is a move taking a wrong edge between two existing states **THEN** the fix changes one edge row

### Requirement: A technology names its checked source
`docs/technology-sources.md` SHALL hold one row for each installation prerequisite, optional ones included, and each direct build plugin:
its official source, the version used (an unpinned one names why), the date checked. A refresh re-checks rows over 90 days; no test reads the clock.
#### Scenario: A technology with no checked source
- **WHEN** a prerequisite or a direct build plugin has no row in `docs/technology-sources.md`, or a row lacks its source, version or date
- **THEN** `TechnologySourcesTest` fails naming it
