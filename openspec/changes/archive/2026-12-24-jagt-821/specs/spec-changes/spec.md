## ADDED Requirements

### Requirement: A repository owes a change only where its diff touches a covered path
A project's `specs.covers` SHALL list globs of its own paths the specs describe, every path where unset (`SpecCoverage`).
A repository whose diff touches no covered path SHALL owe and fold no change; a diff jagt cannot read counts as touching one.
#### Scenario: A diff outside the covered paths
- **WHEN** `flows` names `covers: ["src/**"]` and ABC-42 changes only `tests/login.yml` there **THEN** the hand-back owes and the ship folds no change
#### Scenario: A diff touching a covered path
- **WHEN** `flows` names `covers: ["src/**"]` and ABC-42 changes `src/login.js` there **THEN** its change is gated as where `covers` is unset
#### Scenario: A diff jagt cannot read
- **WHEN** git cannot list ABC-42's changed paths in `flows` **THEN** its change is gated, and one WARN line `specs diff unread` names the cause

## MODIFIED Requirements

### Requirement: A fixed bug names its case
A fixed bug SHALL be written as one WHEN/THEN from the real timeline, then matched against the capability's scenarios by WHEN and state.
Its commit says `Case: existing <scenario>`, `Case: new <scenario>` or `Case: none`.
#### Scenario: A THEN that is itself wrong
- **WHEN** the code follows a scenario whose THEN is wrong **THEN** the spec changes first, and an owner question is asked if it contradicts the code
#### Scenario: A fix restores a stated scenario
- **WHEN** a defect breaks what a scenario's WHEN and THEN already say **THEN** the commit names it as `Case: existing` and fixes the test that missed it
#### Scenario: A fix for a state the spec does not name
- **WHEN** the trigger has a scenario but not the defect's state or timing **THEN** the change adds one before the code, and the commit says `Case: new`
#### Scenario: A fix to the build
- **WHEN** a defect lies in a Gradle file, a CI workflow or the harness **THEN** the commit says `Case: none` and owes no scenario

### Requirement: A task continues what exists
Every task SHALL name, before it is built, the requirement or decision it continues, as
[its `Spec` link](#requirement-a-tasks-spec-links-a-requirement-or-a-decision).
It SHALL also name its kind and sphere, the mechanism it extends and its glossary terms, per the
[template](../../../docs/defect-investigation.md). A task that needs a new pattern, decision or term SHALL NOT be
built until the owner decides it.
#### Scenario: A task naming no home
- **WHEN** a task names no requirement or decision it continues **THEN** it is not built
#### Scenario: A task needing something new
- **WHEN** a task needs a pattern, decision or term that does not exist **THEN** it stops with a question to the owner, and nothing of it is built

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
- **WHEN** a task's `Spec` names a capability without a requirement **THEN** it is not built until it names the requirement or the decision it continues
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
