## REMOVED Requirements
### Requirement: A fixed bug adds a chart region only for a condition of its own
**Reason**: A fix adding a mechanism is the principle `A fix brings no new mechanism`; the requirement moves to `principles`.
**Migration**: See `openspec/specs/principles/spec.md`.

### Requirement: A third-party technology names the source it was checked against
**Reason**: A technology a sphere adopts keeps its source (decision 0180); the requirement moves to `principles`.
**Migration**: See `openspec/specs/principles/spec.md`.

## ADDED Requirements
### Requirement: A scenario is pinned by a test that names it
A scenario's ID SHALL be `<capability>/<slug of its title>`, and a test SHALL name each scenario it pins by a marker (decision 0321).
The marker is `@Tag("scenario:<id>")` in JUnit, `// scenario: <id>` in a board test and `# scenario: <id>` in a bats file or an eval case.
`testsFor` SHALL run each test naming a scenario of a change delta.
#### Scenario: A marker names no scenario
- **WHEN** a marker names an ID no spec holds **THEN** `scenario-tags-name-a-scenario` fails naming it
#### Scenario: A scenario no test pins
- **WHEN** a change leaves more scenarios unpinned than `unpinned-scenarios` allows **THEN** it fails naming each
#### Scenario: A change touches a scenario
- **WHEN** a change delta holds a scenario a test names **THEN** `testsFor` runs that test
