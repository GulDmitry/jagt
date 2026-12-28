## ADDED Requirements

### Requirement: Every end-to-end flow runs when a path they all cross changes
A changed path under a prefix of the task's `ext.testsForCrossing` SHALL name each suite of its set ending in that prefix's suffix.
Governs: `orchestrator-backend/build-logic/src/main/java/dev/jagt/gradle/testsfor/TestTasks.java`

#### Scenario: A change under a path every flow crosses
- **WHEN** a class under `flow/` changes and no flow names it **THEN** `testsFor` prints `:e2eTest` with every `*FlowTest`, no other e2e suite
- **AND** a class outside every crossed prefix names no flow it is not named by
