## MODIFIED Requirements

### Requirement: Every end-to-end flow runs when a path they all cross changes
A path changed under a prefix in `ext.testsForCrossing`, relative to the backend, SHALL name each suite of its set with that prefix's suffix.
`e2eTest` crosses `flow/`; `boardTest` crosses `flow/` and the board's assets.
Governs: `orchestrator-backend/build-logic/src/main/java/dev/jagt/gradle/testsfor/TestTasks.java`

#### Scenario: A change under a path every flow crosses
- **WHEN** a class under `flow/` changes and no flow names it **THEN** `testsFor` prints `:e2eTest` with every `*FlowTest`, no other e2e suite
- **AND** a class outside every crossed prefix names no flow it is not named by
#### Scenario: A change to a class under flow/ or to a board asset
- **WHEN** a class under `flow/` or a file under `board/` changes **THEN** `testsFor` prints `:boardTest` with every board suite
