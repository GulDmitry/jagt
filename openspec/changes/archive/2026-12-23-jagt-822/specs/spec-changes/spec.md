## MODIFIED Requirements

### Requirement: A Defect-family commit carries its postmortem
A commit with `Defect-family: <A-M>` SHALL carry `Case: new <scenario> | existing <scenario> | none`
and one trailer each of `Written: <introducing sha>`, `Uncaught: <layer> — <why>` and `Unseen: <why>`.
Each answer names its durable fix. `Uncaught` SHALL start with one of the six [template](../../../docs/defect-investigation.md) layers.
`FixedBugCaseFitness` SHALL fail a Defect-family commit after its cutoff without `Case`,
or touching main code with neither an openspec file nor `Case: existing`.
#### Scenario: A fix without a case
- **WHEN** a Defect-family commit has no `Case` trailer **THEN** the rule test names it
#### Scenario: A main-code fix naming a new case without a spec file
- **WHEN** a Defect-family commit touches main code, says `Case: new` and holds no openspec file **THEN** the rule test names it
#### Scenario: An Uncaught trailer naming no layer
- **WHEN** a commit's `Uncaught` starts with no layer **THEN** the rule test names it

## ADDED Requirements

### Requirement: A repeat fix closes its class by structure
A Defect-family commit is a repeat when its `Class` was fixed within 14 days, or its `Written` is a fix (decision 0308).
A repeat SHALL name a fitness row, rule test or type in `Prevents`. Else it says its class's register row is open with a proposal.
The rule starts at decision 0308's commit date, never retroactive.
#### Scenario: A repeat closed by a test alone
- **WHEN** a repeat's `Prevents` names only a test **THEN** the rule test names the commit and the structural options
#### Scenario: A repeat closed by structure
- **WHEN** a repeat's `Prevents` names a fitness row, a rule test or a type **THEN** the rule test passes it
