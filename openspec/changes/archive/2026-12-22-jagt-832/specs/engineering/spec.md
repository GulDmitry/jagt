## ADDED Requirements

### Requirement: A narrow run does only its own work
A run filtered with `--tests` SHALL run no jqwik property, and a quick run SHALL leave the slow gates to the release gate.
#### Scenario: A run is filtered to one class
- **WHEN** a module's `test` runs with `--tests` **THEN** only the named classes run and `propertyTest` stays out of it (`PropertyTestsTest`)
- **AND** an unfiltered `test`, `check` and `propertyTest` still run every property
#### Scenario: A quick run
- **WHEN** a run is given `-Pquick`, which the turbo pace sets **THEN** `propertyTest`, the JaCoCo agent and report, and `pitestDiff` do not run
- **AND** compile, Checkstyle, PMD, the touched modules' unit tests and the fitness rule tests still run (`PropertyTestsTest`, `QuickRunTest`)
