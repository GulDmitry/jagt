## ADDED Requirements

### Requirement: An end-to-end flow runs when a main class it names changes
`testsFor` SHALL print a line per task marked `ext.testsForByName`, naming each suite of its set that names a changed main class.
Governs: `orchestrator-backend/build-logic/src/main/java/dev/jagt/gradle/testsfor/TestsNaming.java`
Governs: `orchestrator-backend/build-logic/src/main/java/dev/jagt/gradle/testsfor/Reached.java`

#### Scenario: A flow names a changed main class
- **WHEN** a main class changes and an `e2e` suite names it **THEN** `testsFor` prints `:e2eTest --tests '*<Flow>'` for that suite and for no other
- **AND** a source set whose task is not marked is named as a `batch:` line
