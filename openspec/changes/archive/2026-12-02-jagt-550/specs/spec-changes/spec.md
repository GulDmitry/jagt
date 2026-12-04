## ADDED Requirements

### Requirement: The specification is the single source
What jagt does SHALL live in `openspec/specs/`, why in `docs/decisions/`, its words in the glossary.
Every other text SHALL link to them or be checked against them by a test; none SHALL restate them by hand.
#### Scenario: A derived text drifts
- **WHEN** a derived text says other than its source
- **THEN** the test pinning it names the text and its source

### Requirement: One entry point leads to every part by links
AGENTS.md SHALL link one index, `openspec/specs/README.md`, of at most 200 lines.
It SHALL list each capability once with its Purpose, grouped by domain, and link the decisions, glossary and principles.
Each level SHALL link the next: index, spec, requirement, then decision or symbol. A fact SHALL be found by links and search.
#### Scenario: A capability is added
- **WHEN** a spec is added
- **THEN** the index lists it once with its Purpose, or its test fails
#### Scenario: The index outgrows its page
- **WHEN** the index passes 200 lines
- **THEN** it splits one level deep, each part linked from it
