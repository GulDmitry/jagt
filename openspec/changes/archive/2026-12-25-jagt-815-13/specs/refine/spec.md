## MODIFIED Requirements

### Requirement: An accepted fix no item matches is named for removal
The role SHALL name each accepted fix older than `unmatchedDays` that no item matched inside those days, with the request that made it.
Once per interval it SHALL open one request per such fix on `jagt/refine-remove-<class>`, holding one decision record draft naming the fix.
The role SHALL then record `removal`, naming the request, and SHALL merge nothing.

#### Scenario: An accepted fix matches nothing
- **WHEN** a fix was accepted 200 days ago and no item of its class came in 180 days **THEN** its request is named for removal
- **AND** a fix accepted 20 days ago, or one with an item 10 days ago, is not

#### Scenario: A removal is proposed
- **WHEN** a fix is named for removal **THEN** one request opens with one draft file and the newest event is `removal`

#### Scenario: A removal has no home
- **WHEN** `homes` holds no `architecture` row **THEN** no branch is pushed and no request opens
