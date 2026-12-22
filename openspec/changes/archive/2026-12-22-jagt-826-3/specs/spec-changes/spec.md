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

### Requirement: A ship folds the change into the specs
`ship` SHALL validate and archive every open change of the task (`<task>` and `<task>-<n>`) in each of its
repositories. It does so before the session is told to commit (`SpecFold`). The delta so reaches the request beside the code.
A change that does not validate refuses the ship, and the task does not move.
#### Scenario: A valid change
- **WHEN** you `ship ABC-42` with a valid `openspec/changes/abc-42/`
- **THEN** it moves to `openspec/changes/archive/<date>-abc-42/` and the main specs carry its delta in the commit
#### Scenario: A later round
- **WHEN** a round after the first ship changes behaviour
- **THEN** the session opens `abc-42-2`, since `abc-42` is archived; an archived change owes nothing more

### Requirement: A project names where its specs live
A project's `specs.path` SHALL name its spec root inside a repository, and `specs.project` the project whose repository
holds it; unset, a repository's own `openspec/` is read (`TaskSpecs`). The gate and the fold SHALL read that root in the
task's worktree of the project named. A task holding none is refused, told to ask for that project with `needsProject`.
A change SHALL be the task's whatever the case of its name, its slug included.
#### Scenario: Specs in another repository
- **WHEN** `api` names `specs/openspec` in `docs`, and ABC-42 holds a worktree of both with `ABC-42-login` open there
- **THEN** the hand-back gate validates `specs/openspec/changes/ABC-42-login` in the `docs` worktree
#### Scenario: The spec repository is not on the task
- **WHEN** `api` names its specs in `docs`, and ABC-42 holds no worktree of `docs`
- **THEN** the hand-back and the ship are refused, naming `needsProject: docs`
#### Scenario: A root the CLI cannot read
- **WHEN** a project's spec root is not a folder named `openspec`
- **THEN** the hand-back is refused saying so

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
A task's `Spec` SHALL be `openspec/specs/<capability>/spec.md#<Requirement title>`, or a `docs/decisions/NNNN-<name>.md` a spec links.
#### Scenario: A task names only a capability
- **WHEN** a task's `Spec` names a capability without a requirement
- **THEN** it is not built until it names the requirement or the decision it continues
#### Scenario: A task names a decision no spec links
- **WHEN** a task's `Spec` names a decision that no spec links
- **THEN** the guard refuses it and names the unresolved `Spec`
