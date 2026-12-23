## MODIFIED Requirements

### Requirement: A third-party technology names the source it was checked against
`docs/technology-sources.md` SHALL hold one row for each installation prerequisite, optional ones included, and each direct build plugin:
its official source, the version used (an unpinned one names why), the date checked. A refresh re-checks rows over 90 days; no test reads the clock.
#### Scenario: A technology with no checked source
- **WHEN** a prerequisite or a direct build plugin has no row in `docs/technology-sources.md`, or a row lacks its source, version or date
- **THEN** `TechnologySourcesTest` fails naming it
