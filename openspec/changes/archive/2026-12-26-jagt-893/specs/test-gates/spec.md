## MODIFIED Requirements

### Requirement: Every test run ends in mutants on the diff
Every test run SHALL end in mutants on the diff, each survivor judged. The same diff SHALL mutate once.
#### Scenario: A changed line is mutated
- **WHEN** a main line changes **THEN** `pitestDiff` ends every `test` listing the survivors on it; the board's JS: Stryker on demand
#### Scenario: The same diff runs again
- **WHEN** `pitestDiff` runs on a diff it already judged **THEN** `pitestDiffSurvivors` is UP-TO-DATE and prints the stored survivors
- **AND** a changed line or class bytecode mutates again
#### Scenario: A changed class is tested through another class's test
- **WHEN** a class is tested only through another class's test **THEN** `pitestDiff` runs that test against its mutants
- **AND** `targetTests` stays `dev.jagt.*`; pitest's coverage analysis picks each mutant's tests, never the class's own name
- **AND** no property class and no `FitnessTest` runs against a mutant
#### Scenario: Modules mutate one after another
- **WHEN** a diff reaches several modules **THEN** their `pitest` tasks run one at a time, each on every core