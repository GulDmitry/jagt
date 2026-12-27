# test-gates Specification

## Purpose
Holds the gates every test run passes: standard, time limit, coverage floor and mutants; read it before adding or loosening a test gate.

## Requirements

### Requirement: A test is held to the standard of its kind
A test SHALL reach an assertion, build a class through production's constructor and share only a builder, a fake or a scanner.
#### Scenario: A test breaks the standard
- **WHEN** a test asserts nothing, adds a helper method or a second constructor, or names no main class
- **THEN** `assertionless-tests`, `test-helper-methods`, `test-builder-calls`, `constructors-called-from-main` or `test-naming` fails

### Requirement: Every run ends within a limit
A suite and a gate SHALL have a ceiling: an overrun warns, 3x stops it as hung, only fresh runs show a slowdown.
A run filtered with `--tests` SHALL run no property, an unfiltered one every property; a quick run (`-Pquick`, the turbo pace) SHALL skip
properties, JaCoCo and `pitestDiff` and keep compile, lint and the unit and rule tests (`PropertyTestsTest`, `QuickRunTest`).
#### Scenario: A suite or a gate overruns
- **WHEN** a suite runs past its ceiling and passes **THEN** it is green and one WARN line names suite, minutes, load and power state
- **AND** a run at 3x its ceiling is stopped, named hung; with `-Ptimed=false`, as on CI, no run gets a limit or a time record
#### Scenario: A run declares no limit
- **WHEN** a test task or a CI job declares none **THEN** `unlimited-runs` or `ci-jobs-without-timeout` fails

### Requirement: Every module keeps a coverage floor
A module SHALL keep 80 percent line coverage, the root's floor its measured ratio.
#### Scenario: A module falls under the floor
- **WHEN** a module's line ratio is under its floor **THEN** `test` fails naming the module and its ratio (JaCoCo); board JS: c8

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