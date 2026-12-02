## ADDED Requirements

### Requirement: A task continues what exists
Every task SHALL name, before it is built, the spec requirement, `docs/features.md` line or decision it continues.
It SHALL also name its kind and sphere, the mechanism it extends and its glossary terms, per the
[template](../../../docs/defect-investigation.md). A task that needs a new pattern, decision or term SHALL NOT be
built until the owner decides it.
#### Scenario: A task naming no home
- **WHEN** a task names no spec requirement, features line or decision it continues
- **THEN** it is not built
#### Scenario: A task needing something new
- **WHEN** a task needs a pattern, decision or term that does not exist
- **THEN** it stops with a question to the owner, and nothing of it is built

## MODIFIED Requirements

### Requirement: A defect is investigated before it is fixed
A bug task SHALL record one verdict of a heavy model, analysis only, before its fix is built.
It is one of: the fix holds, a test layer is missing (which), the architecture has a hole and the task stops for the owner.
A Defect-family commit SHALL also carry `Kind`, `Holds` and `Prevents`, per the
[template](../../../docs/defect-investigation.md); `FixedBugCaseFitness` fails one lacking any.
#### Scenario: A fix without its investigation
- **WHEN** a Defect-family commit after the investigation cutoff lacks `Kind`, `Holds` or `Prevents`
- **THEN** the rule test names the commit and the missing trailer
#### Scenario: A fix needing an architecture change
- **WHEN** the fix needs a change to the architecture
- **THEN** the task stops with a question to the owner before the fix is built
