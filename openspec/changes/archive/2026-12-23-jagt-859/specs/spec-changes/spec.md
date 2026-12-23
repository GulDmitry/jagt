## MODIFIED Requirements

### Requirement: A Defect-family commit carries its postmortem
A commit with `Defect-family: <A-M>` SHALL carry `Case: new <scenario> | existing <scenario> | none`
and one trailer each of `Class: <class>`, `Uncaught: <layer> — <why>` and `Prevents: <row, test, scenario or guard>`.
No other postmortem trailer is required ([0317](../../../docs/decisions/0317-a-fix-commit-carries-class-uncaught-and-prevents.md)).
`Uncaught` SHALL start with one of the [template](../../../docs/defect-investigation.md)'s layers.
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
- **WHEN** a Defect-family commit carries `Class`, `Uncaught` and `Prevents` and no `Written`, `Unseen`, `Kind`, `Holds` or `Spec` **THEN** both pass it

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
