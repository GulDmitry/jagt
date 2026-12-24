## MODIFIED Requirements

### Requirement: A class with an open request is not proposed again
The ledger SHALL keep, per class, the events `proposed`, `accepted`, `rejected`, `removal`, `removed` and `kept`.
The newest is the class's standing, none is `watching`.
A class whose newest event is `proposed` SHALL NOT be proposed again.

#### Scenario: A request is open
- **WHEN** a class past the threshold has a `proposed` event as its newest **THEN** no proposal is made for it

### Requirement: An accepted fix no item matches is named for removal
The role SHALL name each accepted fix older than `unmatchedDays` that no item matched inside those days, with the request that made it.
A fix whose removal is requested SHALL NOT be named again.
After a removed fix, items SHALL cluster as for a new class; after a kept fix, as after an accepted one.

#### Scenario: An accepted fix matches nothing
- **WHEN** a fix was accepted 200 days ago and no item of its class came in 180 days **THEN** its request is named for removal
- **AND** a fix accepted 20 days ago, or one with an item 10 days ago, is not

#### Scenario: A removal is settled
- **WHEN** a class's newest event is `removed` and three tasks recorded it since **THEN** it is a cluster not marked recurred
- **AND** with `kept` it is a cluster marked recurred, and with either no removal is named again

## REMOVED Requirements

### Requirement: A recurred class is proposed as a decision record draft
**Reason**: moved to `refine-requests`.

### Requirement: A request's description is the ledger's
**Reason**: moved to `refine-requests`.

### Requirement: A proposed request's fate is the host's word
**Reason**: moved to `refine-requests`, which also settles a removal.
