## MODIFIED Requirements

### Requirement: One entry point leads to every part by links
AGENTS.md SHALL link one index, `openspec/specs/README.md`, of at most 200 lines.
It SHALL list each capability once with its Purpose, grouped by domain, and link the decisions, glossary and principles.
Each level SHALL link the next: index, spec, requirement, then decision or symbol. A fact SHALL be found by links and search.
Relative links from AGENTS.md SHALL reach every tracked Markdown file of `docs/`, `openspec/specs/` and the root pages;
an exemption names its path and its reason.
#### Scenario: A capability is added
- **WHEN** a spec is added
- **THEN** the index lists it once with its Purpose, or its test fails
#### Scenario: The index outgrows its page
- **WHEN** the index passes 200 lines
- **THEN** it splits one level deep, each part linked from it
#### Scenario: An unlinked document
- **WHEN** a tracked document in scope is linked from nowhere reachable from AGENTS.md
- **THEN** `DocLinksTest` fails naming it

## ADDED Requirements

### Requirement: A third-party technology names the source it was checked against
`docs/technology-sources.md` SHALL hold one row for each tool of the installation prerequisites and each direct plugin of the build:
its official source, the version jagt uses and the date checked. A refresh re-checks a row older than 90 days; no test reads the clock.
#### Scenario: A technology with no checked source
- **WHEN** a prerequisite or a direct build plugin has no row in `docs/technology-sources.md`, or a row lacks its source, version or date
- **THEN** `TechnologySourcesTest` fails naming it
