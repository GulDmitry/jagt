## ADDED Requirements

### Requirement: A proposed request's fate is the host's word
Each tick the role SHALL read the request of every class whose newest event is `proposed`, from the project `refine.yml` names.
A merged request SHALL record `accepted` and a request closed unmerged `rejected`, each naming the request.
An open request, or one the host could not be read for, SHALL record nothing and be read again next tick.

#### Scenario: A request is merged
- **WHEN** the host says a proposed request is merged **THEN** the class's newest event is `accepted`, naming the request

#### Scenario: A request is closed unmerged
- **WHEN** the host says a proposed request is closed **THEN** the class's newest event is `rejected`, naming the request

#### Scenario: A request is still open
- **WHEN** the host says a proposed request is open **THEN** no event is recorded

#### Scenario: The host cannot be read
- **WHEN** the read of a request fails **THEN** one WARN names the class and the cause, and no event is recorded

#### Scenario: A settled class is not read again
- **WHEN** a class's newest event is `accepted` or `rejected` **THEN** the host is not asked about it

#### Scenario: No project is named
- **WHEN** `project` is empty **THEN** the host is not asked about any request
