## MODIFIED Requirements

### Requirement: A recurred class is proposed as a decision record draft
Once per interval the role SHALL open one request per proposal whose home is `architecture`.
The branch is `jagt/refine-<class>`, in the project `refine.yml` names.
The branch SHALL hold one file under the home's path: a decision record draft with status proposed, the class's items and no root cause.
The role SHALL then record `proposed` naming the request, and SHALL merge nothing.

#### Scenario: A recurred class is due
- **WHEN** a class recurred after its accepted fix and `project` is configured **THEN** one request opens on its branch
- **AND** the branch holds one draft file
- **AND** the class's newest event is `proposed`, naming the request

#### Scenario: A home has no drafter
- **WHEN** a proposal's home is `skill` or `brief` **THEN** no branch is pushed and no request opens
- **AND** the class stays `watching`

#### Scenario: Proposals are made once per interval
- **WHEN** the interval has not passed **THEN** no proposal is made and no model is asked

#### Scenario: No project is named for a request
- **WHEN** `project` is empty **THEN** no branch is pushed and no request opens

## REMOVED Requirements

### Requirement: A check or a rule is proposed only where a replay proves it
**Reason**: Moved to the capability `refine-change`, split in three requirements.
**Migration**: Read `openspec/specs/refine-change/spec.md`.

### Requirement: An unproven change opens no request
**Reason**: Moved to the capability `refine-change`.
**Migration**: Read `openspec/specs/refine-change/spec.md`.
