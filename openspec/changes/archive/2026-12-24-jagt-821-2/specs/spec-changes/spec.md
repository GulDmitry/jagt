## MODIFIED Requirements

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

### Requirement: A task's Spec links a requirement or a decision
A task's `Spec` SHALL be `openspec/specs/<capability>/spec.md#<Requirement title>`, or a `docs/decisions/NNNN-<name>.md` a spec links.
#### Scenario: A task names only a capability
- **WHEN** a task's `Spec` names only a capability **THEN** it is not built until it names its requirement or decision
#### Scenario: A task names a decision no spec links
- **WHEN** a task's `Spec` names a decision that no spec links **THEN** the guard refuses it and names the unresolved `Spec`
