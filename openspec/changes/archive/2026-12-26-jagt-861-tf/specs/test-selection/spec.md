## ADDED Requirements

### Requirement: A property class runs where its module has the property task
`testsFor` SHALL print a `propertyTest` line only for a jqwik class of a module that applies the property-tests plugin.
Governs: `orchestrator-backend/build-logic/src/main/java/dev/jagt/gradle/testsfor/TestsNaming.java`
#### Scenario: A jqwik class sits in a module with no property task
- **WHEN** a test class importing jqwik lives in a module that applies no property-tests plugin
- **THEN** `testsFor` runs it under that module's `test` task
- **AND** no `propertyTest` line names that module
