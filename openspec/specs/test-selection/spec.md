# test-selection Specification
## Purpose
Holds how `testsFor` derives the tests a change runs; read it before adding a source set, a module or a path kind to it.

## Requirements

### Requirement: The test selection is derived, never listed
`testsFor` SHALL derive the modules, source sets, included builds and the tests a path reaches from the build files and the test sources.
No list of paths, modules or suites SHALL be kept by hand.
A path no suite reaches SHALL be named.
A content scan SHALL read no file over 1 MiB.
Governs: `orchestrator-backend/build-logic/src/main/java/dev/jagt/gradle/testsfor/**`
Governs: `orchestrator-backend/build-logic/src/test/resources/unreached-paths.txt`
#### Scenario: A path reaches no suite
- **WHEN** a tracked path is read by no test, no fitness row and no build, and `unreached-paths.txt` does not list it
- **THEN** `TestsForCoverageTest` fails naming it, and `testsFor` prints `tests-for: no suite reaches <path>` for it
- **AND** a path is listed in `unreached-paths.txt` only with its reason
#### Scenario: A test imports a changed main class
- **WHEN** a main class changes **THEN** `testsFor` runs every test that imports it or names it from its own package
- **AND** `TestsForCoverageTest` fails naming a test it leaves out
#### Scenario: A test source or a shared test class changes
- **WHEN** a test source or a shared test class (a `testFixtures` class, a builder, a fake, a `*WorldModel`) changes
- **THEN** `testsFor` runs every test that is it, imports it or names it from its own package, in every module that sees it
- **AND** `TestsForCoverageTest` fails naming a test it leaves out
#### Scenario: A source set or a module appears
- **WHEN** a folder `src/<set>/java` or an `include` line is added **THEN** `testsFor` compiles and lints it with no edit of `build-logic`
#### Scenario: A test reads a new folder
- **WHEN** a test names a path in a literal **THEN** a change under it runs that test; its helpers' literals count
- **AND** a test that lists the tracked files runs for a path its regex literals match
- **AND** `TestsForCoverageTest` fails naming a root rule test left out when a main class under its path literal changes
#### Scenario: A large data file sits in the checkout
- **WHEN** an untracked file over 1 MiB holds a word a test names **THEN** no scan finds the file and none reads it into memory; `RepoTest` pins it

### Requirement: A property class runs where its module has the property task
`testsFor` SHALL print a `propertyTest` line only for a jqwik class of a module that applies the property-tests plugin.
Governs: `orchestrator-backend/build-logic/src/main/java/dev/jagt/gradle/testsfor/TestsNaming.java`
#### Scenario: A jqwik class sits in a module with no property task
- **WHEN** a test class importing jqwik lives in a module that applies no property-tests plugin
- **THEN** `testsFor` runs it under that module's `test` task
- **AND** no `propertyTest` line names that module

### Requirement: A printed line runs on the host that prints it
`testsFor` SHALL resolve the time-limit binary once from PATH, `timeout` first, else `gtimeout`, and print every line with the resolved name.
Governs: `orchestrator-backend/build-logic/src/main/java/dev/jagt/gradle/testsfor/Timeout.java`
#### Scenario: The host has only gtimeout
- **WHEN** PATH holds `gtimeout` and no `timeout` **THEN** every printed line begins `gtimeout <seconds>`; with both, `timeout` is used
#### Scenario: The host has neither binary
- **WHEN** PATH holds neither **THEN** lines print with no prefix and stderr says `tests-for: no timeout or gtimeout on PATH`

### Requirement: An end-to-end flow runs when a main class it names changes
`testsFor` SHALL print a line per task marked `ext.testsForByName`, naming each suite of its set that names a changed main class.
Governs: `orchestrator-backend/build-logic/src/main/java/dev/jagt/gradle/testsfor/TestsNaming.java`
Governs: `orchestrator-backend/build-logic/src/main/java/dev/jagt/gradle/testsfor/Reached.java`

#### Scenario: A flow names a changed main class
- **WHEN** a main class changes and an `e2e` suite names it **THEN** `testsFor` prints `:e2eTest --tests '*<Flow>'` for that suite and for no other
- **AND** a source set whose task is not marked is named as a `batch:` line
- **AND** `TestsForCoverageTest` fails naming an e2e suite left out when a main class it names changes

### Requirement: Every end-to-end flow runs when a path they all cross changes
A path changed under a prefix in `ext.testsForCrossing`, relative to the backend, SHALL name each suite of its set with that prefix's suffix.
`e2eTest` crosses `flow/`; `boardTest` crosses `flow/` and the board's assets.
Governs: `orchestrator-backend/build-logic/src/main/java/dev/jagt/gradle/testsfor/TestTasks.java`

#### Scenario: A change under a path every flow crosses
- **WHEN** a class under `flow/` changes and no flow names it **THEN** `testsFor` prints `:e2eTest` with every `*FlowTest`, no other e2e suite
- **AND** a class outside every crossed prefix names no flow it is not named by
#### Scenario: A change to a class under flow/ or to a board asset
- **WHEN** a class under `flow/` or a file under `board/` changes **THEN** `testsFor` prints `:boardTest` with every board suite
