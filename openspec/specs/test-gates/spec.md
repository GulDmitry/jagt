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

### Requirement: A suite touches only its own repositories
A forked test run SHALL see no git location variable and no user or system git config.
A suite SHALL leave the git config of the repository around it as it found it.
Governs: `orchestrator-backend/gradle/git-test-env.gradle`
Governs: `orchestrator-backend/usecase/src/testFixtures/java/dev/jagt/orchestrator/testing/EnclosingRepoConfigUnchanged.java`

#### Scenario: A suite runs inside a git command
- **WHEN** `git bisect run` or `git rebase --exec` runs a suite, and so exports `GIT_DIR`
- **THEN** the test fork sees no `GIT_DIR`, `GIT_WORK_TREE`, `GIT_COMMON_DIR`, `GIT_INDEX_FILE`, `GIT_OBJECT_DIRECTORY` or `GIT_PREFIX`
- **AND** `GIT_CONFIG_GLOBAL` is `/dev/null` and `GIT_CONFIG_NOSYSTEM` is `1`

#### Scenario: A suite writes the config around it
- **WHEN** a suite ends with the git config of the repository around its working directory, a worktree's shared one included, changed
- **THEN** `EnclosingRepoConfigUnchanged` restores it and fails the suite naming the file

### Requirement: Each end-to-end context lives in a workspace of its own
Each Spring context of an end-to-end suite SHALL live in a workspace no other context writes.
Governs: `orchestrator-backend/src/e2e/java/dev/jagt/orchestrator/e2e/FlowWorldModel.java`

#### Scenario: Two flow contexts live in one fork
- **WHEN** two cached contexts of `e2eTest` live in one fork, the jobs of each running while the other's flows run
- **THEN** each has its own root, state file, Master token and repositories (`FlowWorldModel.OwnWorld`), so neither acts on the other's task
- **AND** a flow class ending with a task on its context's board fails (`FlowWorldModel.LeavesNoTask`)
