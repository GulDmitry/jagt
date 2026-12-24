# spec-changes Specification

## Purpose
Holds the spec change a task adds and how jagt gates and folds it; read it before changing a hand-back or a ship's fold.

## Requirements

### Requirement: A hand-back carries a valid change
In a repository holding `openspec/`, a session's REVIEW_PENDING SHALL be refused until `openspec/changes/<task>/` holds a `proposal.md` and is valid
(`HandBackDue`, `adapter/worktree/OpenSpec`).
It is valid when it says `skip_specs: true`, or validates strict and a trial archive on a copy applies it.
The refusal is the CLI's own words, with the archive's diagnostic code and fix.
A plan is not gated. The session names the change `<key>-<slug>` and writes its text; it never archives.
#### Scenario: No change opened
- **WHEN** a session hands back ABC-42 in a repository holding `openspec/` with no `openspec/changes/abc-42/`
- **THEN** it is refused, told to set `skip_specs: true` where no behaviour changes, else to write the delta as `openspec instructions` says
#### Scenario: A change without a proposal
- **WHEN** `openspec/changes/abc-42/` validates but holds no `proposal.md` **THEN** the hand-back is refused naming `proposal.md`
#### Scenario: An invalid change
- **WHEN** `openspec/changes/abc-42/` holds no delta and no `skip_specs: true`
- **THEN** the hand-back is refused with what `openspec validate --strict` said
#### Scenario: A repository keeping no specs
- **WHEN** the repository holds no `openspec/` **THEN** nothing is owed
#### Scenario: A delta archive cannot apply
- **WHEN** a change validates but names a requirement archive cannot apply (MODIFIED of a missing one, ADDED of an existing one)
- **THEN** the hand-back is refused with the diagnostic code and message the archive gave
#### Scenario: A change removes a capability's last requirement
- **WHEN** a change removes a capability's last requirement and its `.openspec.yaml` lacks `retire_capabilities: true`
- **THEN** the hand-back is refused naming `retire_capabilities: true`
#### Scenario: A session finishes its change
- **WHEN** a session has written the delta of its change
- **THEN** it reports REVIEW_PENDING and runs no `openspec archive`; the fold moves the change at ship

### Requirement: A ship folds the change into the specs
`ship` SHALL validate and archive every open change of the task (`<task>` and `<task>-<n>`) in each of its
repositories. It does so before the session is told to commit (`SpecFold`). The delta so reaches the request beside the code.
A change that does not validate refuses the ship, and the task does not move.
#### Scenario: A valid change
- **WHEN** you `ship ABC-42` with a valid `openspec/changes/abc-42/`
- **THEN** it moves to `openspec/changes/archive/<date>-abc-42/` and the main specs carry its delta in the commit
#### Scenario: A later round
- **WHEN** a round after the first ship changes behaviour
- **THEN** the session opens `abc-42-2`, since `abc-42` is archived; an archived change owes nothing more

### Requirement: The CLI reports nothing home
jagt SHALL run the `openspec` CLI with `OPENSPEC_TELEMETRY=0` (`OpenSpecCli`).
A repository holding `openspec/` is refused naming the install, which is the human's to fix, when the CLI is missing or older than 2.4.2.
That version is the OpenSpec row of [`docs/technology-sources.md`](../../../docs/technology-sources.md).
#### Scenario: CLI missing
- **WHEN** the CLI is not installed and the repository holds `openspec/` **THEN** the hand-back is refused naming `npm i -g @fission-ai/openspec`
#### Scenario: CLI too old
- **WHEN** the CLI reports 2.4.1 and the repository holds `openspec/`
- **THEN** the hand-back and the ship are refused naming `npm i -g @fission-ai/openspec@2.4.2`

### Requirement: A project names where its specs live
A project's `specs.path` SHALL name its spec root inside a repository, and `specs.project` the project whose repository
holds it; unset, a repository's own `openspec/` is read (`TaskSpecs`). The gate and the fold SHALL read that root in the
task's worktree of the project named. A task holding none is refused, told to ask for that project with `needsProject`.
A change SHALL be the task's whatever the case of its name, its slug included.
#### Scenario: Specs in another repository
- **WHEN** `api` names `specs/openspec` in `docs`, and ABC-42 holds a worktree of both with `ABC-42-login` open there
- **THEN** the hand-back gate validates `specs/openspec/changes/ABC-42-login` in the `docs` worktree
#### Scenario: The spec repository is not on the task
- **WHEN** `api` names its specs in `docs`, and ABC-42 holds no worktree of `docs`
- **THEN** the hand-back and the ship are refused, naming `needsProject: docs`
#### Scenario: A root the CLI cannot read
- **WHEN** a project's spec root is not a folder named `openspec` **THEN** the hand-back is refused saying so

### Requirement: A fixed bug names its case
A fixed bug SHALL be written as one WHEN/THEN from the real timeline, then matched against the capability's scenarios by WHEN and state.
Its commit says `Case: existing <scenario>`, `Case: new <scenario>` or `Case: none`.
#### Scenario: A THEN that is itself wrong
- **WHEN** the code follows a wrong THEN **THEN** the spec changes first, asking the owner if it contradicts the code
#### Scenario: A fix restores a stated scenario
- **WHEN** a defect breaks a stated scenario **THEN** the commit says `Case: existing` and fixes the test that missed it
#### Scenario: A fix for a state the spec does not name
- **WHEN** a scenario names the trigger but not the defect's state or timing **THEN** the change adds one first, and the commit says `Case: new`
#### Scenario: A fix to the build
- **WHEN** a defect lies in a Gradle file, a CI workflow or the harness **THEN** the commit says `Case: none` and owes no scenario

### Requirement: A Defect-family commit carries its postmortem
A commit with `Defect-family: <A-M>` SHALL carry `Case: new <scenario> | existing <scenario> | none`
and one trailer each of `Class: <class>`, `Uncaught: <layer> — <why>` and `Prevents: <row, test, scenario or guard>`.
`Uncaught` SHALL start with a layer of the [template](../../../docs/defect-investigation.md).
`FixedBugCaseFitness` SHALL fail a Defect-family commit after its cutoff without `Case`,
or touching main code with neither an openspec file nor `Case: existing`.
#### Scenario: A fix without a case
- **WHEN** a Defect-family commit has no `Case` trailer **THEN** the rule test names it
#### Scenario: A main-code fix naming a new case without a spec file
- **WHEN** a Defect-family commit touches main code, says `Case: new` and holds no openspec file **THEN** the rule test names it
#### Scenario: An Uncaught trailer naming no layer
- **WHEN** a commit's `Uncaught` starts with no layer **THEN** the rule test names it
#### Scenario: A fix without Class, Uncaught or Prevents
- **WHEN** a Defect-family commit lacks `Class`, `Uncaught` or `Prevents` **THEN** the rule test and the guard name the missing trailer
#### Scenario: A fix with only the three
- **WHEN** a Defect-family commit carries `Class`, `Uncaught` and `Prevents` and no `Written`, `Unseen`, `Kind`, `Holds` or `Spec`
- **THEN** both pass it ([0317](../../../docs/decisions/0317-a-fix-commit-carries-class-uncaught-and-prevents.md))

### Requirement: A defect is investigated before it is fixed
A bug task SHALL be created at priority high with `Broken`, `Written`, `Uncaught`, `Unseen` and `Prevents`.
Before its fix, its notes SHALL hold `Cause:` with each code site and `Plan:` with the steps.
They SHALL also hold one verdict: the fix holds, a test layer is missing, or the architecture has a hole.
#### Scenario: A fix needing an architecture change
- **WHEN** the fix needs a change to the architecture **THEN** the task stops with a question to the owner before the fix is built
#### Scenario: A bug created without its analysis
- **WHEN** a bug task is created without `Broken`, `Written`, `Uncaught`, `Unseen` or `Prevents`, or below priority high
- **THEN** the guard refuses it and names the missing field
#### Scenario: A bug started without its plan
- **WHEN** a bug task is set In Progress and its notes hold no `Cause:` or `Plan:` **THEN** the guard refuses it

### Requirement: A task continues what exists
Every task SHALL name, before it is built, the requirement or decision it continues, as
[its `Spec` link](#requirement-a-tasks-spec-links-a-requirement-or-a-decision).
It SHALL also name its kind and sphere, the mechanism it extends and its glossary terms, per the
[template](../../../docs/defect-investigation.md). A task that needs a new pattern, decision or term SHALL NOT be
built until the owner decides it.
#### Scenario: A task naming no home
- **WHEN** a task names no requirement or decision it continues **THEN** it is not built
#### Scenario: A task needing something new
- **WHEN** a task needs a pattern, decision or term that does not exist **THEN** it stops with an owner question, nothing built

### Requirement: Every Purpose is one line the index repeats
A spec's Purpose SHALL be one line of 50 to 160 characters with no link, saying what the capability holds and when to read it.
`openspec/specs/README.md` SHALL hold one table per domain, a row per capability: its link, then its Purpose character for character.
Its head SHALL link the decisions, the glossary and the principles.
#### Scenario: A capability is added
- **WHEN** a spec is added and the index has no row for it **THEN** `SpecIndexTest` fails naming the capability
#### Scenario: A Purpose changes
- **WHEN** a Purpose and its index row differ **THEN** `SpecIndexTest` fails naming the capability

### Requirement: A task's Spec links a requirement or a decision
A task's `Spec` SHALL be `openspec/specs/<capability>/spec.md#<Requirement title>`, or a `docs/decisions/NNNN-<name>.md` a spec links.
#### Scenario: A task names only a capability
- **WHEN** a task's `Spec` names only a capability **THEN** it is not built until it names its requirement or decision
#### Scenario: A task names a decision no spec links
- **WHEN** a task's `Spec` names a decision that no spec links **THEN** the guard refuses it and names the unresolved `Spec`

### Requirement: One entry point leads to every part by links
AGENTS.md SHALL link one index, `openspec/specs/README.md`, of at most 200 lines.
It SHALL list each capability once with its Purpose, grouped by domain, and link the decisions, glossary and principles.
Each level SHALL link the next: index, spec, requirement, then decision or symbol. A fact SHALL be found by links and search.
Relative links from AGENTS.md SHALL reach every tracked Markdown file of `docs/`, `openspec/specs/` and the root pages;
an exemption names its path and its reason.
#### Scenario: A capability is added
- **WHEN** a spec is added **THEN** the index lists it once with its Purpose, or its test fails
#### Scenario: The index outgrows its page
- **WHEN** the index passes 200 lines **THEN** it splits one level deep, each part linked from it
#### Scenario: An unlinked document
- **WHEN** a tracked document in scope is linked from nowhere reachable from AGENTS.md **THEN** `DocLinksTest` fails naming it

### Requirement: A spec changes only by its change
A commit editing a spec's body under `openspec/specs/` SHALL carry the archived change that did it (`SpecEditByChangeFitness`).
A Purpose edit needs none. A size limit is met inside a delta, never by a direct edit.
`SpecsValidTest` SHALL fail naming each spec or change that `openspec validate --strict` refuses.
`testsFor` SHALL name it for any `openspec/` file. A missing or older CLI fails it, naming the install.
#### Scenario: A direct edit of a requirement
- **WHEN** a commit since the last release edits a requirement of a spec and holds no `openspec/changes/archive/` file
- **THEN** the rule test names the commit and the spec
#### Scenario: A Purpose edit
- **WHEN** a commit changes only a spec's Purpose **THEN** the rule test passes it
#### Scenario: A spec or change the CLI refuses
- **WHEN** a spec or an open change fails `openspec validate --strict` **THEN** `SpecsValidTest` names its type, id and issue

### Requirement: A repeat fix closes its class by structure
A Defect-family commit is a repeat when its `Class` was fixed within 14 days, or its `Written` is a fix (decision 0308).
A repeat SHALL name a fitness row, rule test or type in `Prevents`. Else it says its class's register row is open with a proposal.
The rule starts at decision 0308's commit date, never retroactive.
#### Scenario: A repeat closed by a test alone
- **WHEN** a repeat's `Prevents` names only a test **THEN** the rule test names the commit and the structural options
#### Scenario: A repeat closed by structure
- **WHEN** a repeat's `Prevents` names a fitness row, a rule test or a type **THEN** the rule test passes it

### Requirement: A scenario is pinned by a test that names it
A scenario's ID SHALL be `<capability>/<slug of its title>`, and a test SHALL name each scenario it pins by a marker (decision 0321).
The marker is `@Tag("scenario:<id>")` in JUnit, `// scenario: <id>` in a board test and `# scenario: <id>` in a bats file or an eval case.
`testsFor` SHALL run each test naming a scenario of a change delta.
#### Scenario: A marker names no scenario
- **WHEN** a marker names an ID no spec holds **THEN** `scenario-tags-name-a-scenario` fails naming it
#### Scenario: A scenario no test pins
- **WHEN** a change leaves more scenarios unpinned than `unpinned-scenarios` allows **THEN** it fails naming each
#### Scenario: A change touches a scenario
- **WHEN** a change delta holds a scenario a test names **THEN** `testsFor` runs that test

### Requirement: A session's plan names where its task sits
A session's `plan.md` SHALL name the spec requirement it continues; a bug's also its module, kind and whether the fix stays in today's architecture.
#### Scenario: A bug plan omits its place, or the fix needs a new pattern
- **WHEN** a bug's `plan.md` names no module, or says nothing of today's architecture **THEN** the Master SHALL answer not ready, naming that line
- **WHEN** a session's fix needs a new architectural pattern **THEN** it SHALL report `outcome=question` before any code

### Requirement: A repository owes a change only where its diff touches a covered path
A project's `specs.covers` SHALL list globs of its own paths the specs describe, every path where unset (`SpecCoverage`).
A repository whose diff touches no covered path SHALL owe and fold no change; a diff jagt cannot read counts as touching one.
#### Scenario: A diff outside the covered paths
- **WHEN** `flows` names `covers: ["src/**"]` and ABC-42 changes only `tests/login.yml` there **THEN** the hand-back owes and the ship folds no change
#### Scenario: A diff touching a covered path
- **WHEN** `flows` names `covers: ["src/**"]` and ABC-42 changes `src/login.js` there **THEN** its change is gated as where `covers` is unset
#### Scenario: A diff jagt cannot read
- **WHEN** git cannot list ABC-42's changed paths in `flows` **THEN** its change is gated, and one WARN line `specs diff unread` names the cause
