## MODIFIED Requirements
### Requirement: Documents stay inside their budgets and link true
A rule, a page, a decision and a spec SHALL stay within their line budgets, and every relative link and anchor SHALL reach its target.
Governs: `openspec/specs/**`, `docs/rules/**`, `docs/decisions/**`
#### Scenario: A document outgrows its budget
- **WHEN** a decision passes 50 lines, a rule 100 or a page 200 **THEN** `decision-lines`, `rule-lines` or `page-lines` fails naming it
#### Scenario: A link is broken
- **WHEN** a relative link or an anchor reaches nothing **THEN** `DocLinksTest` fails
### Requirement: Practices name their checks
A scenario of this capability SHALL name only test classes that exist, and every rule under `docs/rules` SHALL be reached from practices.
Every row of the `AGENTS.md` read-first table SHALL have one case in `docs/eval`: a typical task and the files it needs.
Governs: `.claude/rules/*.md`, `scripts/guards/read-first.sh`, `docs/practices.md`, `orchestrator-backend/build-logic/src/main/java/dev/jagt/gradle/testsfor/**`
#### Scenario: A requirement governs a path that is gone
- **WHEN** a `Governs:` glob of a requirement matches no file **THEN** `SpecGovernsTest` fails naming the requirement and the glob
- **AND** `testsFor` prints each requirement whose glob matches a changed path as a `read: openspec/specs/<name>/spec.md#<title>` line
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
