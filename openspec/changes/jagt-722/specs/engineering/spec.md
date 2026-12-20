## MODIFIED Requirements

### Requirement: Every source set is formatted, linted and analysed
Spotless, Checkstyle, PMD and Error Prone with NullAway SHALL cover every source set of every module, tests included, with no warning allowed.
#### Scenario: A touched source set is analysed by PMD
- **WHEN** a file of a source set changes **THEN** `testsFor` lists that source set's `pmd` task beside its Checkstyle task
