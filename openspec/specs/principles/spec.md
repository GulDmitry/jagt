# principles Specification

## Purpose
Holds the ideology every change to jagt keeps; read it before proposing a new mechanism, term, decision or check.

## Requirements

### Requirement: The specification is the single source of truth
What jagt does SHALL live in `openspec/specs/`, why in `docs/decisions/`, its words in the glossary.
Every other text SHALL link to them or be checked against them by a test
([0276](../../../docs/decisions/0276-the-specification-is-the-single-source-reached-by-progressive-disclosure.md)).

#### Scenario: A derived text drifts
- **WHEN** a derived text says other than its source
- **THEN** the test pinning it fails, naming the text

### Requirement: Every rule and fact lives in one home
Every rule, fact, list and setting SHALL live in one home file; every other text SHALL link to it, never restate it.

#### Scenario: A second copy is found
- **WHEN** a change meets a rule stated in two files
- **THEN** one copy stays and the other becomes a link to it, in the same change

### Requirement: Stability comes before features
jagt SHALL grow inside its current architecture, its terms and its features; a task SHALL extend the mechanism that exists.

#### Scenario: An existing mechanism fits
- **WHEN** a task can be built on an existing mechanism or on a new one
- **THEN** it extends the existing one

### Requirement: Nothing new lands before the owner decides it
A new pattern, decision, concept or term SHALL be the owner's decision, taken before its code
([spec-changes](../spec-changes/spec.md#requirement-a-task-continues-what-exists)).

#### Scenario: A task needs a new term
- **WHEN** a task needs a term the glossary lacks
- **THEN** it stops with a question to the owner, and nothing of it is built

### Requirement: A fix brings no new mechanism
A fix SHALL change only what exists; a fix that needs a new mechanism SHALL stop for the owner, so no fix breaks what works.

#### Scenario: A fix needs a new mechanism
- **WHEN** a bug can be fixed only by a mechanism jagt lacks
- **THEN** the task stops with a question to the owner before the fix is built

### Requirement: Deterministic beats judged
A trigger, a guard and a legal-move set SHALL be the machine's; only judgement SHALL be a model's.
A rule SHALL be held by a check that fails on drift, never by a reader's memory.
A procedure with one right answer SHALL be a script with exit codes, and a model SHALL act only on its exits.

#### Scenario: A rule can be checked
- **WHEN** a rule can be decided from the tree
- **THEN** a rule test or a fitness function holds it

#### Scenario: A procedure has one right answer
- **WHEN** a procedure has one right answer
- **THEN** it is a script with exit codes, and the model reacts only to the exits

### Requirement: A model rung follows fixed facts and cost
A model rung SHALL come from fixed facts of the work (kind, size, the check that went red), never a model's reading;
a model routes only what none decides.
Work SHALL start on the cheapest rung and climb on a red check: its own check, then effort, then the next model.
A rung SHALL stay only while its expected cost, fallback included, is below the next rung's on recorded runs.
Context SHALL be cut before model price ([agent-work](../../../docs/agent-work.md#model-routing)).

#### Scenario: A rung is chosen
- **WHEN** work needs a model rung
- **THEN** its kind, size and red check choose the rung, and a model routes only what no such fact decides

#### Scenario: A check goes red
- **WHEN** work on the cheapest rung meets a red check
- **THEN** it climbs: the check the model runs itself, then effort, then the next model

#### Scenario: A rung costs more than the next
- **WHEN** a rung's recorded expected cost, fallback included, exceeds the next rung's
- **THEN** the rung is dropped

#### Scenario: A cheap model re-reads a large context
- **WHEN** a cheap model would re-read a large context
- **THEN** the context is cut before a model is priced

### Requirement: A unit knows what it needs, never who uses it
A unit SHALL name no caller, surface or feature, in its code or its comments; no abstraction SHALL leak through it.

#### Scenario: A unit names its caller
- **WHEN** a class or its comment names who calls it
- **THEN** the review rejects it, and `RingsFitness` fails where it imports an outer ring

### Requirement: Composition is pinned by small tests
A composition of units SHALL be pinned by a small test building them through the constructors production uses
([testing](../../../docs/rules/testing.md)).

#### Scenario: Two units are wired together
- **WHEN** a change wires one unit into another
- **THEN** a test builds both as production does and pins what they do together

### Requirement: No tracked file names its user
No tracked file SHALL name a user's employer, project, ticket, skill, machine or local setup; such names SHALL live only in git-ignored files.

#### Scenario: A tracked file names a local setup
- **WHEN** a change writes a real project name or a home path into a tracked file
- **THEN** it is not committed until the name moves to a git-ignored file

### Requirement: A check holds for all code
A check, linter or convention SHALL cover every module and every source set, tests included; a narrower scope SHALL carry its why
([0162](../../../docs/decisions/0162-a-check-holds-for-all-code.md)).
The rule texts an agent reads (role briefs, eval cases, specs, `AGENTS.md`, `docs/rules`) SHALL name no container or service technology.
Only a driver's or engine's own spec or page MAY name it, listed by name in the row `container-words-in-rule-texts`.

#### Scenario: A rule skips the tests
- **WHEN** a fitness function covers only main sources
- **THEN** it is widened to every source set, or its row names why not

#### Scenario: A brief names a container tool
- **WHEN** a role brief, an eval case, a spec or a rule page outside the listed exceptions names a container tool or a database
- **THEN** `container-words-in-rule-texts` fails naming the file; the text says the setup's own start, status or stop command

### Requirement: Each sphere's industry standard is jagt's floor
Architecture, code quality, testing, QA, security, operations and supply chain SHALL each meet their industry standard;
a departure SHALL have its decision record ([0180](../../../docs/decisions/0180-each-spheres-industry-standard-is-jagts-floor.md)).

#### Scenario: A standard row does not fit
- **WHEN** jagt departs from a row of a sphere's standard
- **THEN** a decision record names the row and why

### Requirement: Agent-work practices carry their proof
A practice of agent work SHALL be kept in `docs/agent-work.md`, vendor-neutral, reached from `README.md` by links.
Its proof SHALL be a figure of jagt's recorded real use or a large vendor's published result, never a synthetic run.

#### Scenario: A cold session looks for the agent setup
- **WHEN** a light-model session on a fresh clone is asked for the most effective agent harness setup
- **THEN** it reads `docs/agent-work.md`, pinned by the `docs-agent-work` docs-eval case

### Requirement: A configured behaviour is no defect
A behaviour the human's config or choice produces SHALL be reported as configured, naming its key and file.
It SHALL NOT be filed as a defect, fixed or blamed on the human.
The Master and triage briefs SHALL carry the rule; a defect is only where jagt failed to surface the behaviour.

#### Scenario: A wait comes from the human's config
- **WHEN** a task waits at a step `roles.master.mine` keeps for the human
- **THEN** the report names `roles.master.mine` and its file and calls the wait configured, with no defect, fix or blame

#### Scenario: The human calls designed behaviour a bug
- **WHEN** the human reports behaviour that works as designed or configured as a bug
- **THEN** the answer shows the evidence (key, spec requirement, code site) and no code changes

### Requirement: A fact is a typed observation
A fact the chart reads from outside SHALL be an `Observation`: ids, enums, numbers and booleans, naming its coverage,
what the read saw of what the source holds. Every observation type SHALL have an unread variant with its cause.
Text from a model, a CLI screen, git or the code host SHALL NOT become a fact unparsed
([0291](../../../docs/decisions/0291-every-fact-the-chart-reads-is-a-typed-observation.md), `observations-typed`).

#### Scenario: A read sees part of its source
- **WHEN** a read lists a capped page of what the host holds
- **THEN** its observation is the unread variant naming the cause, and no caller maps it to true, false, empty or a default
- **AND** the next read starts again, never keyed by a fallback

#### Scenario: A fact carries text
- **WHEN** an observed record or an `Observation` has a `String`, `Optional<String>`, `List<String>` or `JsonNode` component
- **THEN** `observations-typed` counts it, and the count only falls

#### Scenario: A model's answer is read
- **WHEN** a class depending on `port/assistant` builds an `Observation`
- **THEN** `observations-typed` counts it: a model's answer is a judgement, never an observation

### Requirement: A chart region needs a condition of its own
A condition that must hold across moves and needs its own exit SHALL become a region or state of the TaskChart (decision 0110).
A wrong edge between existing states SHALL be one edge row.
#### Scenario: A flag that outlives moves
- **WHEN** a defect is a condition surviving several moves and ending only on its own event
- **THEN** the fix adds a region or state with that exit
#### Scenario: A move landing on the wrong state
- **WHEN** a defect is a move taking a wrong edge between two existing states **THEN** the fix changes one edge row

### Requirement: A technology names its checked source
`docs/technology-sources.md` SHALL hold one row for each installation prerequisite, optional ones included, and each direct build plugin:
its official source, the version used (an unpinned one names why), the date checked. A refresh re-checks rows over 90 days; no test reads the clock.
#### Scenario: A technology with no checked source
- **WHEN** a prerequisite or a direct build plugin has no row in `docs/technology-sources.md`, or a row lacks its source, version or date
- **THEN** `TechnologySourcesTest` fails naming it

### Requirement: A port read answers a Reading
A port method reading an outside source SHALL answer a `Reading`: `Read` holding the fact, `Unreadable` with its cause, `Refused` naming
the seam whose credential the source rejected, or `Gone` where the source holds nothing. No caller SHALL map an `Unreadable` or `Refused`
reading to true, false or empty. A port read answering an `Optional`, a boolean, a collection or an `Answer` is counted by `port-reads-typed`,
which only falls.
#### Scenario: A session record that cannot be read
- **WHEN** the session record or its directory cannot be read while jagt asks about an open exchange, the human's words or the log
- **THEN** the transcript answers `Unreadable`, never a closed exchange, an empty list or a missing log; the window is not held for a human
#### Scenario: A session with no record
- **WHEN** the session kept no record **THEN** the transcript answers `Gone`, never an open or a closed exchange
#### Scenario: A port read answers untyped
- **WHEN** a non-read port method returns an `Optional`, a boolean, a collection or an `Answer` **THEN** `port-reads-typed` counts it
#### Scenario: A code host read the host refused
- **WHEN** the host rejects the CLI's credential **THEN** the code host answers `Refused` naming the CLI, and no note counts as resolved
- **AND** a note read the host cannot answer is `Unreadable` carrying the host's sentence, never an empty list
#### Scenario: A code host jagt could not reach
- **WHEN** the host does not answer a pipeline read **THEN** it is `Unreadable`, `UNREACHED` or `FAILED`, and no stop counts it
#### Scenario: A release feed that errs
- **WHEN** the release feed answers a server error **THEN** the read is `Unreadable` and the reach mark names the feed
