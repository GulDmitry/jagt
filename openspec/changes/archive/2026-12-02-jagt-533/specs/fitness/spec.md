## ADDED Requirements

### Requirement: The merged coverage report reads only the modules this build runs
The report behind `test-reach` SHALL read only modules whose `test` task is in the task graph, their execution data and classes.
#### Scenario: Data left by an earlier run
- **WHEN** a filtered `:core:test` ran earlier and the gate now runs the tests of other modules
- **THEN** the merged report holds no class of a module whose `test` task is not in the build
