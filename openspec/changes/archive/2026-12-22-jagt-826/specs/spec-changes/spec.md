## MODIFIED Requirements

### Requirement: A hand-back carries a valid change
In a repository holding `openspec/`, a session's REVIEW_PENDING SHALL be refused until `openspec/changes/<task>/` is valid
(`HandBackDue`, `adapter/worktree/OpenSpec`).
It is valid when it says `skip_specs: true`, or validates strict and a trial archive on a copy applies it.
The refusal is the CLI's own words. A plan is not gated: it lists the change, written once the plan is approved.
The session writes its change's text; applying the plan and archiving are jagt's, so it never archives.

#### Scenario: No change opened
- **WHEN** a session hands back ABC-42 in a repository holding `openspec/` with no `openspec/changes/abc-42/`
- **THEN** it is refused, told to set `skip_specs: true` where no behaviour changes, else to write the delta as `openspec instructions` says

#### Scenario: An invalid change
- **WHEN** `openspec/changes/abc-42/` holds no delta and no `skip_specs: true`
- **THEN** the hand-back is refused with what `openspec validate --strict` said

#### Scenario: A repository keeping no specs
- **WHEN** the repository holds no `openspec/`
- **THEN** nothing is owed

#### Scenario: A delta archive cannot apply
- **WHEN** a change validates but names a requirement archive cannot apply (MODIFIED of a missing one, ADDED of an existing one)
- **THEN** the hand-back is refused with what the validator said

#### Scenario: A change removes a capability's last requirement
- **WHEN** a change removes a capability's last requirement and its `.openspec.yaml` lacks `retire_capabilities: true`
- **THEN** the hand-back is refused naming `retire_capabilities: true`

#### Scenario: A session finishes its change
- **WHEN** a session has written the delta of its change
- **THEN** it reports REVIEW_PENDING and runs no `openspec archive`; the fold moves the change at ship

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
