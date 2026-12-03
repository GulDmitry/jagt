## ADDED Requirements

### Requirement: Every Purpose is one line the index repeats
A spec's Purpose SHALL be one line of 50 to 160 characters with no link, saying what the capability holds and when to read it.
`openspec/specs/README.md` SHALL hold one table per domain, a row per capability: its link, then its Purpose character for character.
Its head SHALL link the decisions, the glossary and the principles.

#### Scenario: A capability is added
- **WHEN** a spec is added and the index has no row for it
- **THEN** `SpecIndexTest` fails naming the capability

#### Scenario: A Purpose changes
- **WHEN** a Purpose and its index row differ
- **THEN** `SpecIndexTest` fails naming the capability

### Requirement: A task's Spec links a requirement or a decision
A task's `Spec` SHALL be `openspec/specs/<capability>/spec.md#<Requirement title>` or `docs/decisions/NNNN-<name>.md`.

#### Scenario: A task names only a capability
- **WHEN** a task's `Spec` names a capability without a requirement
- **THEN** it is not built until it names the requirement or the decision it continues

## MODIFIED Requirements

### Requirement: A task continues what exists
Every task SHALL name, before it is built, the requirement or decision it continues, as
[its `Spec` link](#requirement-a-tasks-spec-links-a-requirement-or-a-decision).
It SHALL also name its kind and sphere, the mechanism it extends and its glossary terms, per the
[template](../../../docs/defect-investigation.md). A task that needs a new pattern, decision or term SHALL NOT be
built until the owner decides it.
#### Scenario: A task naming no home
- **WHEN** a task names no requirement or decision it continues
- **THEN** it is not built
#### Scenario: A task needing something new
- **WHEN** a task needs a pattern, decision or term that does not exist
- **THEN** it stops with a question to the owner, and nothing of it is built
