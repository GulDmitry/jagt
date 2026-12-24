## REMOVED Requirements

### Requirement: A recurred class is proposed as a decision record draft
**Reason**: Every home has a drafter now, so the requirement is reworded as one for every proposal.

## ADDED Requirements

### Requirement: A proposal is opened as a request
Once per interval the role SHALL open one request per proposal.
The branch is `jagt/refine-<class>`, in the project `refine.yml` names.
A proposal whose home is `architecture` SHALL hold one file under the home's path.
That file is a decision record draft with status proposed, the class's items and no root cause.
Any other home holds the files of its kept change.
The role SHALL then record `proposed` naming the request, and SHALL merge nothing.

#### Scenario: A recurred class is due
- **WHEN** a class recurred after its accepted fix and `project` is configured **THEN** one request opens on its branch
- **AND** the branch holds one draft file
- **AND** the class's newest event is `proposed`, naming the request

#### Scenario: Proposals are made once per interval
- **WHEN** the interval has not passed **THEN** no proposal is made and no model is asked

#### Scenario: No project is named for a request
- **WHEN** `project` is empty **THEN** no branch is pushed and no request opens
