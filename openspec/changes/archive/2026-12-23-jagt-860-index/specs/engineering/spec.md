## MODIFIED Requirements
### Requirement: Practices name their checks
A scenario of this capability SHALL name only test classes that exist, and every rule under `docs/rules` SHALL be reached from practices.
Every row of the `AGENTS.md` read-first table SHALL have one case in `docs/eval`: a typical task and the files it needs.
Governs: `.claude/rules/*.md`, `scripts/guards/read-first.sh`, `docs/practices.md`
Governs: `orchestrator-backend/build-logic/src/main/java/dev/jagt/gradle/testsfor/**`, `openspec/specs/governs.md`
#### Scenario: A governed path is gone or a main file is governed by no spec
- **WHEN** a `Governs:` glob of a requirement or a row of `openspec/specs/governs.md` matches no file, or the count of main files no glob matches moves **THEN** `SpecGovernsTest` fails
- **AND** `testsFor` prints each requirement whose glob matches a changed path as a `read: openspec/specs/<name>/spec.md#<title>` line, else the capability page its index row names
#### Scenario: A scenario names a class that is not in the tree
- **WHEN** a scenario of this capability names a test class that exists in no source set **THEN** `EngineeringSpecTest` fails naming it
#### Scenario: A rule is not reached
- **WHEN** a file under `docs/rules` is linked from no row of `docs/practices.md` **THEN** `PracticesPageTest` fails naming it
