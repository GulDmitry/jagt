## MODIFIED Requirements

### Requirement: A hand-back carries a valid change
In a repository holding `openspec/`, a session's REVIEW_PENDING SHALL be refused until `openspec/changes/<task>/` holds a `proposal.md` and is valid
(`HandBackDue`, `adapter/worktree/OpenSpec`).
It is valid when it says `skip_specs: true`, or validates strict and a trial archive on a copy applies it.
The refusal is the CLI's own words, with the archive's diagnostic code and fix.
A plan is not gated. The session names the change `<key>-<slug>` and writes its text; it never archives.

#### Scenario: No change opened
- **WHEN** a session hands back ABC-42 in a repository holding `openspec/` with no `openspec/changes/abc-42/`
- **THEN** it is refused, told to set `skip_specs: true` where no behaviour changes, else to write the delta as `openspec instructions` says

#### Scenario: A change without a proposal
- **WHEN** `openspec/changes/abc-42/` validates but holds no `proposal.md`
- **THEN** the hand-back is refused naming `proposal.md`

#### Scenario: An invalid change
- **WHEN** `openspec/changes/abc-42/` holds no delta and no `skip_specs: true`
- **THEN** the hand-back is refused with what `openspec validate --strict` said

#### Scenario: A repository keeping no specs
- **WHEN** the repository holds no `openspec/`
- **THEN** nothing is owed

#### Scenario: A delta archive cannot apply
- **WHEN** a change validates but names a requirement archive cannot apply (MODIFIED of a missing one, ADDED of an existing one)
- **THEN** the hand-back is refused with the diagnostic code and message the archive gave

#### Scenario: A change removes a capability's last requirement
- **WHEN** a change removes a capability's last requirement and its `.openspec.yaml` lacks `retire_capabilities: true`
- **THEN** the hand-back is refused naming `retire_capabilities: true`

#### Scenario: A session finishes its change
- **WHEN** a session has written the delta of its change
- **THEN** it reports REVIEW_PENDING and runs no `openspec archive`; the fold moves the change at ship

## ADDED Requirements

### Requirement: A spec changes only by its change
A commit editing a spec's body under `openspec/specs/` SHALL carry the archived change that did it (`SpecEditCommits`).
A Purpose edit needs none. A size limit is met inside a delta, never by a direct edit.

#### Scenario: A direct edit of a requirement
- **WHEN** a commit since the last release edits a requirement of a spec and holds no `openspec/changes/archive/` file
- **THEN** the rule test names the commit and the spec

#### Scenario: A Purpose edit
- **WHEN** a commit changes only a spec's Purpose
- **THEN** the rule test passes it
