# fitness Specification

## Purpose
Holds every automated fitness function declared in fitness.yml; read it before adding a rule or changing a threshold.

## Requirements

### Requirement: fitness.yml is validated before any fitness function runs
Loading `fitness.yml` SHALL fail before any fitness function runs, with a `FitnessConfigException` naming the key.
The causes are an unknown key, a wrong type, a missing threshold, an unknown fitness function id and an unknown selector.
So is what an engine cannot measure: a missing selector, a `measure` its `per` does not size, a `set` naming no source set,
a `regex` that does not compile. Each cause has its own test.
#### Scenario: An unknown key, id or selector, a wrong type or a missing threshold
- **WHEN** a fitness function holds a key outside the fitness function keys
- **THEN** loading fails with a `FitnessConfigException` naming that key and no fitness function runs
- **WHEN** a threshold holds text, a function holds neither `max` nor `min`, or a `max 0` archunit row has `except` but no `exception`
- **THEN** loading fails with a `FitnessConfigException` naming the key or the fitness function
- **WHEN** a fitness function names a `fitness` id no `Fitness` class carries, or a selector outside its engine's grammar
- **THEN** loading fails with a `FitnessConfigException` naming the id or the selector
#### Scenario: A scan function lacking what it measures with
- **WHEN** a scan function is `per: line` without `regex`, holds neither `glob` nor `set`, or sizes with a `per` and `measure` that do not pair
- **THEN** loading fails with a `FitnessConfigException` naming the missing or unsupported selector
- **WHEN** a scan function holds `regex: "("` **THEN** loading fails with a `FitnessConfigException` naming the `regex` key

### Requirement: Every section sits in the reserved tree
`fitness.yml` SHALL hold only `schema`, `extends`, `project` and the reserved tree: the book's four dimensions, then the ISO/IEC 25010
and 25012 characteristic and subcharacteristic names. A reserved section may be empty. Every fitness function sits on a subcharacteristic and
`governs` is one of the closed list.
#### Scenario: A section or a governs value outside its list
- **WHEN** `fitness.yml` holds a section no dimension, characteristic or subcharacteristic names
- **THEN** loading fails with a `FitnessConfigException` naming the section
- **WHEN** a fitness function holds a `governs` value outside the closed list
- **THEN** loading fails with a `FitnessConfigException` naming the value
#### Scenario: An empty reserved section
- **WHEN** a subcharacteristic holds no fitness function **THEN** loading succeeds and the section stays in the report as empty
- **WHEN** a fitness function sits on a dimension or a characteristic
- **THEN** loading fails with a `FitnessConfigException` naming the fitness function

### Requirement: A fitness function reports its number against its threshold
Every fitness function SHALL yield a measured number against a threshold with a direction, `max` or `min`; a zero fitness function is `max 0`.
The report SHALL name the id, the value, the threshold with its direction and every item. A counted kind below its stored number fails
asking to lower it ([0176](../../../docs/decisions/0176-every-kind-has-a-ceiling.md)), whoever measures it, unless the row holds `ratchet: false`.
#### Scenario: A fitness function fails
- **WHEN** a `max 0` fitness function measures two items **THEN** the report names its id, value 2, `max 0` and both items
#### Scenario: A counted kind falls below its number
- **WHEN** a counted row, measured by a scan or by a build tool, measures fewer items than its stored number
- **THEN** it fails naming the row and asking to lower the number to the measured one
- **WHEN** a counted row holds `ratchet: false` and measures fewer than its number **THEN** it passes
#### Scenario: A package-info is no interface
- **WHEN** an `interface: true` row selects the types of a package holding a `package-info`
- **THEN** the `package-info` is not counted and the row measures only its real interfaces

### Requirement: A baselined row fails on a swapped item
A `baseline: true` row SHALL fail on an item its `fitness-baselines/<id>.txt` lacks and on a listed one no longer measured (0382).
#### Scenario: A baselined row swaps an item at an equal count
- **WHEN** a baselined row measures an item its file lacks and lacks one it lists **THEN** it fails naming both

### Requirement: A coded fitness function is a Fitness class found by id
A fitness function only jagt's domain can say SHALL be a Java class implementing `Fitness`, found by id through `ServiceLoader`.
The config holds no script. A `Fitness` class sits in the package `<dimension>.<characteristic>.<subcharacteristic>` of its section.
Its row MAY carry `except`, the names of the files the class leaves out, which the class reads.
#### Scenario: A fitness function found by id
- **WHEN** a function names `fitness: RingsFitness` and a provider carries that id **THEN** the class runs and its items fill the report
#### Scenario: A coded fitness function leaves a file out
- **WHEN** a `Fitness` row holds `except: "Invocation"` **THEN** loading keeps it and the class gets it as a selector
#### Scenario: A class in the wrong package
- **WHEN** a `Fitness` class sits in a package other than its section's **THEN** the structure check fails naming the class and the section

### Requirement: A missing engine, library or tool fails the load
A fitness function whose engine, library or tool is neither on the classpath nor installed SHALL fail the load, unless it is `optional`.
The `FitnessConfigException` names the fitness function and what is missing: `MISSING_ENGINE` or `MISSING_TOOL`.
Core SHALL know an engine only through its provider and the libraries it names.
A provider that cannot load fails as `PROVIDER_FAILED`, a name served twice as `DUPLICATE_ENGINE` or `DUPLICATE_ID`.
#### Scenario: An engine is missing
- **WHEN** a fitness function names an engine no provider serves
- **THEN** loading fails with `MISSING_ENGINE` naming the fitness function and the engine
#### Scenario: A provider cannot be loaded
- **WHEN** a services file names a provider class that is absent or whose initialisation throws
- **THEN** loading fails with `PROVIDER_FAILED` naming the service, with the cause attached
#### Scenario: A name served twice
- **WHEN** two providers carry one engine name or one `Fitness` id **THEN** loading fails with `DUPLICATE_ENGINE` or `DUPLICATE_ID` naming it
#### Scenario: A tool is missing
- **WHEN** a fitness function needs a tool that is not installed and is not `optional`
- **THEN** loading fails with `MISSING_TOOL` naming the fitness function and the tool

### Requirement: One task runs every fitness function and nothing else
`./gradlew fitness` SHALL run every fitness function: declared and coded.
It SHALL print each one's value and threshold, and run one block of the reserved tree when given one.
A function a suite run measures SHALL print its threshold and the last value a check measured, or `no value yet`.
#### Scenario: A block is given
- **WHEN** the task gets one block of the reserved tree **THEN** only that block's fitness functions run
#### Scenario: A suite-measured function was never measured
- **WHEN** a function is measured by a suite run and no check has measured it **THEN** the task prints its threshold and `no value yet`
#### Scenario: A suite-measured function was measured
- **WHEN** a check measured the function at 5 **THEN** the task prints its threshold and `last value 5`

### Requirement: The fitness library names no project
No file of the library SHALL name a project package, ring, path, vendor, framework or build property. The library SHALL build alone.
A value the library needs from the project SHALL be a key of its Gradle extension with a neutral default.
#### Scenario: A project name enters the library
- **WHEN** a library source names `dev.jagt`, a ring, a user path, a framework or a build property of the project
- **THEN** the library's own self-check fails naming the file

### Requirement: A declared scan fitness function may leave files out
A scan function with `except` SHALL leave out every file whose path below the root matches one of its comma-separated globs.
#### Scenario: A file matches the except glob
- **WHEN** a tracked file lies under a path the function's `except` names **THEN** the file is not scanned and no item names it

### Requirement: A module is reached only through its exposed packages
`project.modules` SHALL map each Gradle module's directory to its `exposes` list of package patterns, `..` for every package.
A declared fitness function with `measure: module-isolation` SHALL count each reference from one declared module to another's type
outside its exposed packages. Each item names both modules and both types. A class in no declared module is not checked.
#### Scenario: A reference outside the exposed packages
- **WHEN** a class of one module references a type of another module whose package that module does not expose
- **THEN** the measurement holds an item naming both modules and both types
#### Scenario: A module exposing every package
- **WHEN** the referenced module exposes `..` **THEN** no item is counted for it
#### Scenario: A module without an exposes list
- **WHEN** a module under `project.modules` holds no `exposes` **THEN** loading fails with a `FitnessConfigException` naming the module

### Requirement: A function measuring an empty selection fails
A `max` scan function checking the text, size or presence of the files it selects SHALL fail when the selection holds no file.
A function listing the selected files themselves is not checked.
#### Scenario: A size function matching no file
- **WHEN** a function sizing files by `glob` finds none **THEN** it fails with an item saying the glob matches no file
#### Scenario: A listing of files
- **WHEN** a `max 0` function lists the files its glob matches and none exists **THEN** it passes

### Requirement: project.sourceSets bounds every set
`project.sourceSets` SHALL name the source sets a function's `set` may select, `all` for every source set of every module.
A `set` naming a source set outside them fails the load.
#### Scenario: All source sets
- **WHEN** `project.sourceSets` is `all` and a function holds `set: all` **THEN** every source root of every module is selected
#### Scenario: A listed source set
- **WHEN** `project.sourceSets` lists only `main` and a function holds `set: e2e`
- **THEN** loading fails with a `FitnessConfigException` naming the `set` key

### Requirement: An empty base package means every package
An empty `project.basePackage` SHALL prefix no selector of the archunit engine, so its selectors match in every package.
#### Scenario: No base package
- **WHEN** `project.basePackage` is empty and a function holds `package: fitness.archunit..`
- **THEN** the classes of that package are measured

### Requirement: The test task reads every tracked file
The plugin SHALL declare every tracked file as an input of the `test` task. A cached run then cannot hide a breach.
#### Scenario: A tracked file changes
- **WHEN** a tracked file changes and nothing else does **THEN** the `test` task runs again

### Requirement: A tool that fails fails the check
A tool that exits with a failure code SHALL fail its check; its error stream alone does not, as a scanner logs progress there.
The `ToolFailureException` names the tool, the exit code and the error stream. The vulnerability scan counts exit code 1 as findings found.
#### Scenario: The tool crashes
- **WHEN** the scanner exits with 127 **THEN** the check fails with a `ToolFailureException` naming the exit code
#### Scenario: The tool logs to its error stream
- **WHEN** the scanner exits 0 and writes `scanning` to its error stream **THEN** the check measures the findings it printed

### Requirement: The merged coverage report reads only the modules this build runs
The report behind `test-reach` SHALL read only modules whose `test` task is in the graph, and run only when each measured module's is.
#### Scenario: Data left by an earlier run
- **WHEN** an earlier run left data **THEN** the report holds no class of a module whose `test` task is outside the build
- **WHEN** only some measured modules' `test` tasks run **THEN** the report and the reach checks are skipped, naming why

### Requirement: A CI job runs one gate task
Each job of a workflow SHALL run its work as one `gate<Job>` Gradle task, which `ci-local.sh` runs too; a version read is the one other Gradle line.
#### Scenario: A workflow runs another task
- **WHEN** a workflow line runs `./gradlew test` **THEN** `workflow-gradle-lines` fails naming the workflow

### Requirement: An exception to a named bad practice names a decision holding two agreements
A fitness function MAY carry `exception: "<number>"`, the decision granting the exceptions of its `except` list; a `max 0` archunit row naming a
class in `except` SHALL. That decision's Status SHALL hold a line `Owner approved <date>` and a line `Reviewer agreed <date>, <who>`; so SHALL every
decision whose Status opens a line with `Exception`. An `exception` naming no decision fails the same check. A named bad practice SHALL be a `max 0`
function or a counted ratchet that only falls.
#### Scenario: A decision lacking one agreement
- **WHEN** an exception decision's Status lacks the owner's approval or the reviewer's agreement
- **THEN** `DecisionIndexTest` fails naming the decision
#### Scenario: A first new use of a named practice
- **WHEN** a change adds a `Thread.sleep` to main beyond the ratchet's number
- **THEN** the fitness run fails naming `sleep-in-main`

### Requirement: A loosened threshold names the decision that allows it
`fitnessRaises` SHALL fail on each `fitness.yml` row whose `max` rose or `min` fell since its merge base with `main`,
naming the row and both numbers. A row passes when its `decision:` changed to a record under `docs/decisions/`;
so do a new row, a falling `max` and a rising `min`. The test gate runs it.
#### Scenario: A loosening keeps its decision
- **WHEN** a branch raises a row's `max` from 58 to 59, or lowers its `min`, and keeps `decision: "0176"`
- **THEN** `fitnessRaises` fails naming the row and both numbers
#### Scenario: A raise names a new record
- **WHEN** the raise changes `decision:` to a number whose record exists **THEN** `fitnessRaises` passes

### Requirement: project.contexts declares the homes of the code
`project.contexts` SHALL map each home's name to a `kind` (`core`, `supporting`, `generic`, `layer`, `family` or `kernel`)
and optional `packages` and `capabilities` lists of non-blank patterns. `a.b` names package `a.b` only, `a.b..` it and every package below.
#### Scenario: A home holds a key outside its three
- **WHEN** a home holds a key other than those three **THEN** loading fails naming `project.contexts.<home>.<key>`
#### Scenario: A home lacks its kind or names an unknown one
- **WHEN** a home has no `kind` or one outside the six **THEN** loading fails naming `project.contexts.<home>.kind`
#### Scenario: A pattern list holds a blank pattern or a wrong type
- **WHEN** a list is no list or holds a blank text **THEN** loading fails naming `project.contexts.<home>.packages` or `.capabilities`
#### Scenario: A valid block
- **WHEN** a home of kind `kernel` holds a package pattern, or no `contexts` key exists **THEN** loading keeps it, or an empty map
