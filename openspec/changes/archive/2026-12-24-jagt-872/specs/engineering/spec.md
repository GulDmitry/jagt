## MODIFIED Requirements
### Requirement: Practices name their checks
A scenario of this capability SHALL name only test classes that exist, and every rule under `docs/rules` SHALL be reached from practices.
Every row of the `AGENTS.md` read-first table SHALL have one case in `docs/eval`: a typical task and the files it needs.
Governs: `.claude/rules/*.md`, `scripts/guards/read-first.sh`, `docs/practices.md`
Governs: `orchestrator-backend/build-logic/src/main/java/dev/jagt/gradle/testsfor/**`, `openspec/specs/governs.md`
#### Scenario: A governed path is gone or a main file is governed by no spec
- **WHEN** a `Governs:` glob or a `governs.md` row matches no file, or the ungoverned main-file count moves **THEN** `SpecGovernsTest` fails
- **AND** `testsFor` prints `read: openspec/specs/<name>/spec.md#<title>` per matching requirement, else its index page
- **AND** `testsFor` names `SpecGovernsTest` for a main, board, role or script file or a spec, `PortsMapTest` for a port or `ARCHITECTURE.md`
#### Scenario: A scenario names a class that is not in the tree
- **WHEN** a scenario of this capability names a test class that exists in no source set **THEN** `EngineeringSpecTest` fails naming it
#### Scenario: A rule is not reached
- **WHEN** a file under `docs/rules` is linked from no row of `docs/practices.md` **THEN** `PracticesPageTest` fails naming it
#### Scenario: A rule text changes with no docs-eval case
- **WHEN** a commit changes `AGENTS.md`, a rule page, a spec, a role brief or a skill that no case under `.claude/plugin/docs-evals` names
- **THEN** `docs-eval-coverage.sh` refuses the commit, naming the text
#### Scenario: A read-first row misleads the lightest model
- **WHEN** a row has no case, a case names a file its row lacks, or its task names an expected file **THEN** `DocsCasesTest` fails
- **AND** the lightest model opens a case's files in under 2 of 3 `docsEval` runs in a clone, which fails naming it
