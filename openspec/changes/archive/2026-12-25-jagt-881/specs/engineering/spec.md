## MODIFIED Requirements

### Requirement: Every source set is formatted, linted and analysed
Spotless, Checkstyle, PMD and Error Prone with NullAway SHALL cover every source set of every module, tests included, with no warning allowed.
#### Scenario: Code is unformatted
- **WHEN** a source set is not in google-java-format **THEN** `spotlessApply` rewrites it before `compileJava`; board JS: Prettier
#### Scenario: Code breaks a style rule
- **WHEN** a source set breaks a Checkstyle rule **THEN** `test` waits for the check and fails; board JS: ESLint, `tsc`
#### Scenario: Code breaks an analysis
- **WHEN** any source set breaks Error Prone or NullAway **THEN** its compile fails; `unmarked-packages` holds every package marked
#### Scenario: A touched source set is analysed by PMD
- **WHEN** a file of a source set changes **THEN** `testsFor` lists that source set's `pmd` task beside its Checkstyle task
#### Scenario: A changed main class runs the whole module suite
- **WHEN** a main class of a module changes **THEN** `testsFor` lists that module's whole `test` task, in place of its `--tests` filters
