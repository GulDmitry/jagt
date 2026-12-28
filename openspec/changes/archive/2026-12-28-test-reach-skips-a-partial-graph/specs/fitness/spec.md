## MODIFIED Requirements

### Requirement: The merged coverage report reads only the modules this build runs
The report behind `test-reach` SHALL read only modules whose `test` task is in the graph, and run only when each measured module's is.
#### Scenario: Data left by an earlier run
- **WHEN** an earlier run left data **THEN** the report holds no class of a module whose `test` task is outside the build
- **WHEN** only some measured modules' `test` tasks run **THEN** the report and the reach checks are skipped, naming why
