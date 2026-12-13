## MODIFIED Requirements

### Requirement: A defect is investigated before it is fixed
A bug task SHALL be created at priority high with `Broken`, `Written`, `Uncaught`, `Unseen` and `Prevents`.
Before its fix is built, its notes SHALL hold `Cause:` with each code site and `Plan:` with the steps.
One heavy-model verdict: the fix holds, a test layer is missing, or the architecture has a hole.
A Defect-family commit SHALL also carry `Kind`, `Holds` and `Prevents`, per the
[template](../../../docs/defect-investigation.md); `FixedBugCaseFitness` fails one lacking any.
#### Scenario: A fix without its investigation
- **WHEN** a Defect-family commit after the investigation cutoff lacks `Kind`, `Holds` or `Prevents`
- **THEN** the rule test names the commit and the missing trailer
#### Scenario: A fix needing an architecture change
- **WHEN** the fix needs a change to the architecture
- **THEN** the task stops with a question to the owner before the fix is built
#### Scenario: A bug created without its analysis
- **WHEN** a bug task is created without `Broken`, `Written`, `Uncaught`, `Unseen` or `Prevents`, or below priority high
- **THEN** the guard refuses it and names the missing field
#### Scenario: A bug started without its plan
- **WHEN** a bug task is set In Progress and its notes hold no `Cause:` or `Plan:`
- **THEN** the guard refuses it

### Requirement: A task's Spec links a requirement or a decision
A task's `Spec` SHALL be `openspec/specs/<capability>/spec.md#<Requirement title>`, or a `docs/decisions/NNNN-<name>.md` a spec links.

#### Scenario: A task names only a capability
- **WHEN** a task's `Spec` names a capability without a requirement
- **THEN** it is not built until it names the requirement or the decision it continues

#### Scenario: A task names a decision no spec links
- **WHEN** a task's `Spec` names a decision that no spec links
- **THEN** the guard refuses it and names the unresolved `Spec`
