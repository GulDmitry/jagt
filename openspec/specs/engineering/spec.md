# engineering Specification
## Purpose
Holds every gate of jagt's engineering practices and its check; read it before adding, loosening or removing a gate.

## Requirements

### Requirement: Layers point one way
A project SHALL keep every dependency pointing inward and every package on the map of its kind, each held by a rule test.
No package or class SHALL see one that sees it back; a parent may see its children.
#### Scenario: An inner ring imports an outer one
- **WHEN** a class imports from a ring outside its own **THEN** `rings` fails naming it; board JS: `import-x/no-cycle`, five imports a module
#### Scenario: A package is on no kind
- **WHEN** a package sits on no kind or holds three of a kind with no sub-package **THEN** `PackagesTest` fails; `KindsTest` holds each kind's one job
#### Scenario: An import closes a cycle
- **WHEN** an import, a static constant import included, closes a cycle **THEN** `package-cycles` or `class-cycles` fails naming it

### Requirement: Complexity and size are bounded
A method SHALL read at cognitive complexity 12 at most, a class five collaborators at most, and no block of 75 tokens SHALL repeat.
#### Scenario: A method or a class grows
- **WHEN** a method passes the ceiling, a class takes a sixth collaborator or a test wires over five mocks
- **THEN** `cognitive-complexity`, `collaborators-per-class` or `mocks-per-test` fails and ratchets each kind
- **AND** the board's JS: ESLint `complexity` 12 (cyclomatic) and `max-params` 7
#### Scenario: A block is copied
- **WHEN** a block of 75 tokens appears twice **THEN** `duplication` fails; the board's JS: jscpd

### Requirement: No static state and no lifecycle hook that does work
A static field SHALL be final and immutable. Start work SHALL be an event or a job; stop work a lifecycle after the web server.
#### Scenario: A mutable static
- **WHEN** a class holds mutable static state or a `@PostConstruct`, or starts a thread outside a job and a listener
- **THEN** `static-state`, `post-construct-hooks` or `thread-starts` fails; board JS: ESLint refuses a top-level let or var in `npm run lint`

### Requirement: Tests run at every level of the pyramid
A project SHALL pin its behaviour by unit, property, contract, integration, end-to-end, security and performance tests.
#### Scenario: A level is exercised
- **WHEN** the suites run **THEN** `test` runs units, rules, jqwik reducer properties and `WholeApplicationWiringTest` on the OpenAPI contract
- **AND** `OidcLoginOnTomcatTest` and `PasswordLoginRefusalOnTomcatTest` run over a real servlet; `e2eTest`, `boardTest` and `standTest` end to end
- **AND** the stand's server scenarios fail when app start exceeds 15 s or `/state` p95 of 50 calls exceeds 100 ms
- **AND** `LoopbackOrRootTokenTest`, `NotThePageTest`, `RefusedRequestsTest`, `MasterTokenTest` pin security; board JS: `npm test`, CI's `test` job
#### Scenario: The emulated real-work run
- **WHEN** it runs, by name after a release, server track first **THEN** jagt works two interacting example projects unattended, all on the machine
- **AND** a watching session reads board, `state.json` and logs per step against each case's reaction and end state; a divergence is a finding (0299)
#### Scenario: The simulated world misses a job or a port
- **WHEN** a `BackgroundJob` or a capability is imported by no file of the world in `job/fault`, or a port it answers has no contract-held fake
- **THEN** `jobs-outside-simulation` or `ports-unfaked-in-simulation` fails when its count rises, and asks to lower it when it falls
#### Scenario: A seeded run of any steps
- **WHEN** `FaultScheduleProperties` plays the steps one seed names: faults, presses, host reads, polls, ticks and restarts
- **THEN** after every step the invariants S1 to S7 hold, nothing is told twice and no ERROR line is logged
- **AND** a failure prints its seed and steps, and the same seed replays the same trace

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

### Requirement: Documents stay inside their budgets and link true
A rule, a page, a decision and a spec SHALL stay within their line budgets, and every relative link and anchor SHALL reach its target.
Governs: `openspec/specs/**`, `docs/rules/**`, `docs/decisions/**`
#### Scenario: A document outgrows its budget
- **WHEN** a decision passes 50 lines, a rule 100 or a page 200 **THEN** `decision-lines`, `rule-lines` or `page-lines` fails naming it
#### Scenario: A link is broken
- **WHEN** a relative link or an anchor reaches nothing **THEN** `DocLinksTest` fails

### Requirement: A decision and a feature each have a home
An architectural decision SHALL have its record, a spec capability its `docs/features.md` line, and a spec its purpose.
#### Scenario: A record is unindexed
- **WHEN** a decision record is missing from the index or a capability from the features page
- **THEN** `DecisionIndexTest` or `FeaturesTest` fails; `SpecLimitsTest` holds each spec's purpose and requirement length

### Requirement: Practices name their checks
A scenario of this capability SHALL name only test classes that exist, and every rule under `docs/rules` SHALL be reached from practices.
Every row of the `AGENTS.md` read-first table SHALL have one case in `docs/eval`: a typical task and the files it needs.
Governs: `.claude/rules/*.md`, `scripts/guards/read-first.sh`, `docs/practices.md`
Governs: `openspec/specs/governs.md`
#### Scenario: A governed path is gone or a main file is governed by no spec
- **WHEN** a `Governs:` glob or a `governs.md` row matches no file, or the ungoverned main-file count moves **THEN** `SpecGovernsTest` fails
- **AND** `testsFor` prints `read: openspec/specs/<name>/spec.md#<title>` per matching requirement, else its index page
- **AND** `testsFor` names `SpecGovernsTest` and `PortsMapTest` when the path literals of their sources cover the changed path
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

### Requirement: Every linter rule has one verdict
A rule of PMD, Checkstyle or the board's linters SHALL be on, or off for its aspect's owner or the jagt rule it contradicts.
#### Scenario: A rule is excluded without its row
- **WHEN** `ruleset.xml` excludes a rule absent from `gradle/linters.tsv`, or a row's verdict contradicts the config
- **THEN** `LinterInventoryFitness` fails naming it; `BoardLinterInventoryFitness` holds the board's ESLint, Stylelint and html-validate

### Requirement: Agents act only where a deterministic gate allows
A task SHALL open only from a command or tracker intake. A third party SHALL be a seam chosen in configuration; no vendor is named in code.
#### Scenario: A model opens a task
- **WHEN** a model's answer would open a task
- **THEN** `task-opening-doors` fails; `SeamSelectionTest` and `VendorNamesTest` hold the seams; the brief stays in `session-brief-step-lines`

### Requirement: An outside contributor works only on an issue they hold
An outside contributor SHALL work only on a `help wanted` issue assigned to them. `take.yml` SHALL assign a `/take` commenter
only to an unassigned issue and SHALL comment the holder. `/drop` SHALL unassign the commenter
([decision 0286](../../../docs/decisions/0286-outside-work-comes-through-a-taken-issue.md)).
#### Scenario: A free issue is taken
- **WHEN** a commenter writes `/take` on a `help wanted` issue with no assignee
- **THEN** the commenter is assigned, and the issue gains a comment `Held by <login>. /drop releases it.` (`take.yml`, job `take`)
#### Scenario: A taken issue is refused
- **WHEN** a commenter writes `/take` on a `help wanted` issue that has an assignee
- **THEN** the issue gains the comment `Already taken. Pick an issue with no assignee.` and its assignee is unchanged
#### Scenario: The holder drops the issue
- **WHEN** the assignee writes `/drop` on the issue **THEN** the assignee is unassigned (`take.yml`, job `drop`)

### Requirement: A write to the board carries its origin
A write to the board SHALL carry the page's Origin, a peer other than loopback SHALL authenticate, and an agent door SHALL resolve its caller.
#### Scenario: A foreign page writes
- **WHEN** a request without the board's Origin, or a remote peer with no login, writes **THEN** `NotThePageTest` and `OriginFilterTest` refuse it
#### Scenario: An agent calls a tool
- **WHEN** an agent door caller has no token **THEN** `LoopbackOrRootTokenTest`, `McpProtocolServiceCallerTest` refuse it; `ToolGateTest` gates tools

### Requirement: Liveness, readiness and shutdown are probed
The process SHALL answer a startup, a liveness and a readiness probe, and SHALL stop gracefully on a signal.
#### Scenario: A pod starts and stops
- **WHEN** the image starts or stops **THEN** `KubernetesManifestsTest` holds probes; `ShutdownEndingsTest` each ending; `ClonesHealthTest` readiness

### Requirement: Failure is contained and state recovers
A failed dependency SHALL trip a breaker or be waited out, a bad request answer its error shape, state be written atomically, read across minors.
#### Scenario: A dependency fails
- **WHEN** an assistant or a host fails on infrastructure
- **THEN** `AssistantBreakerTest`, `InfraRetryTest` and `RetryPolicyTest` hold the wait; `AbortedConnectionFilterTest` holds an aborted request
#### Scenario: State is read by a newer minor
- **WHEN** a newer minor reads an older state file or a write is torn **THEN** `AtomicFilesTest` holds the recovery
- **AND** `StateServiceCompatibilityTest` holds every shipped minor's fixture, `docs/server.md` the rollback

### Requirement: Every store and loop is bounded
A store SHALL have a ceiling, a headless call a spend ceiling and a loop a bound per task. The JVM heap SHALL fit the pod; tasks have a cap.
#### Scenario: A bound is reached
- **WHEN** a store, a spend or a loop reaches its bound
- **THEN** it stops naming it; `ImageJvmOptionsTest` holds the heap, `StandSlotsTest` the stand slots, `LoopBreakerTest` the loop

### Requirement: A release carries its bill of materials and its provenance
A release SHALL attach a CycloneDX SBOM, a signed build provenance and a sha256 file, as the release-artifacts capability states.
#### Scenario: A tag is released
- **WHEN** the release job runs on a tag **THEN** `CiWorkflowTest` holds the SBOM, the attestations and the checksums

### Requirement: Rows outside jagt's scope are named
A row of a standard SHALL be listed as not applicable with its why, and a rejected one with its decision.
#### Scenario: A row does not apply
- **WHEN** a standard asks for reusability, HSTS, MFA, WebRTC, stateless processes or scale out
- **THEN** it is out: an application, TLS ends at the ingress, one owner account, no WebRTC, state on `/data` by design, scale out rejected by 0179

### Requirement: Every gate stays wired
JaCoCo, PIT, Spotless, Checkstyle, Error Prone, the ArchUnit rule tests, the vulnerability scan and the pins SHALL stay wired into the build or CI.
#### Scenario: A gate is unwired
- **WHEN** a build file or the workflow stops wiring one of them **THEN** `QualityGatesTest` fails naming it
#### Scenario: A pin is dropped
- **WHEN** a lockfile, the wrapper checksum, an action sha, an image digest or the update bot goes **THEN** `PinningTest` fails naming it

### Requirement: A known vulnerability stops the build
A dependency with a known vulnerability SHALL fail the `test` job of CI, found by osv-scanner on the SBOM of the release jar.
#### Scenario: A dependency is vulnerable
- **WHEN** the scan finds a known vulnerability in a dependency **THEN** the job fails naming it; board JS: `npm audit`
- **AND** a base image's scan fails only on a finding with a published fix; the image upgrades its packages when built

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

### Requirement: The classes the fixes return to are named
`hotSpots` SHALL name the ten main classes most fixed in 30 days and fail when the top count differs from `hotSpots.max`.
#### Scenario: The top count moves or the history is short
- **WHEN** a main class holds more fix commits (`Defect-family:` but `L`) than `hotSpots.max` **THEN** `hotSpots` fails naming it and its count
- **AND** a top count below `hotSpots.max` fails asking to lower it; a checkout of under 30 days of history fails naming what is missing

### Requirement: An open gap is listed by what is missing
A gate no stack meets yet SHALL be listed here by what is missing, never silent, each gap once. The work closing it SHALL write the gate above.
#### Scenario: The open gaps
- **WHEN** `pitestDiff` or the release gate runs **THEN** no rule asserts its limit; a board JS line gets Stryker on demand, never per diff: gaps

### Requirement: A task's wait is reported by reason
`waitReport --task=<id or alias>` SHALL print the task's wall clock, agent active time and human wait by reason, and write nothing.
#### Scenario: A task has waits and session logs
- **WHEN** `waitReport` runs on a task whose record holds waits **THEN** it prints each reason with its count and hours; a wait still open ends now
- **AND** agent active time counts model gaps up to 5 min, tool calls up to 30 min once (shell calls apart), naming each missing log
- **AND** unaccounted time is the wall clock less agent active time, human wait and downtime; it prints ids, durations and reasons only

### Requirement: A class fixed in many families fails the build
The row `families-per-class` SHALL fail when a main class took fix commits of more defect families than its ceiling in 30 days.
It SHALL fail too when the count fell below the ceiling.
#### Scenario: A class gains a family past the ceiling
- **WHEN** fix commits of 30 days touch one main class under more distinct `Defect-family:` values than the ceiling, `L` excepted
- **THEN** `families-per-class` fails naming the class and its families
- **AND** a count below the ceiling fails asking to lower it

### Requirement: A board test runs no live job
The board context SHALL schedule only the job a test ticks; a test seeds the state a job would write through `StateService`
(`boardtest-no-live-job`, `BoardNoLiveJobTest`).

#### Scenario: A board test schedules a production job
- **WHEN** a boardTest builds a second Spring context or job catalog, or runs a job other than `breakable`, or the board context schedules one
- **THEN** `boardtest-no-live-job` counts the line, or `BoardNoLiveJobTest` fails naming the scheduled job
