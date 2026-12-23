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
- **WHEN** a Defect-family commit carries `Class`, `Uncaught` and `Prevents` and no `Written`, `Unseen`, `Kind`, `Holds` or `Spec`
- **THEN** both pass it
