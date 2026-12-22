## MODIFIED Requirements

### Requirement: The CLI reports nothing home
jagt SHALL run the `openspec` CLI with `OPENSPEC_TELEMETRY=0` (`OpenSpecCli`).
A repository holding `openspec/` is refused naming the install, which is the human's to fix, when the CLI is missing or older than 2.4.2.
That version is the OpenSpec row of [`docs/technology-sources.md`](../../../docs/technology-sources.md).
#### Scenario: CLI missing
- **WHEN** the CLI is not installed and the repository holds `openspec/`
- **THEN** the hand-back is refused naming `npm i -g @fission-ai/openspec`
#### Scenario: CLI too old
- **WHEN** the CLI reports 2.4.1 and the repository holds `openspec/`
- **THEN** the hand-back and the ship are refused naming `npm i -g @fission-ai/openspec@2.4.2`

### Requirement: A spec changes only by its change
A commit editing a spec's body under `openspec/specs/` SHALL carry the archived change that did it (`SpecEditCommits`).
A Purpose edit needs none. A size limit is met inside a delta, never by a direct edit.
`SpecsValidTest` SHALL fail naming each spec or change that `openspec validate --strict` refuses.
`testsFor` SHALL name it for any `openspec/` file. A missing or older CLI fails it, naming the install.
#### Scenario: A direct edit of a requirement
- **WHEN** a commit since the last release edits a requirement of a spec and holds no `openspec/changes/archive/` file
- **THEN** the rule test names the commit and the spec
#### Scenario: A Purpose edit
- **WHEN** a commit changes only a spec's Purpose
- **THEN** the rule test passes it
#### Scenario: A spec or change the CLI refuses
- **WHEN** a spec or an open change fails `openspec validate --strict`
- **THEN** `SpecsValidTest` names its type, id and issue
