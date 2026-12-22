## MODIFIED Requirements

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
- **WHEN** a spec or an open change fails `openspec validate --strict`
- **THEN** `SpecsValidTest` names its type, id and issue
