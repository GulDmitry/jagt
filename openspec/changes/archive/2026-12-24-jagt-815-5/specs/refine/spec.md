## ADDED Requirements

### Requirement: A class with an open request is not proposed again
The ledger SHALL keep, per class, the events `proposed`, `accepted` and `rejected`; the newest is the class's standing, none is `watching`.
A class whose newest event is `proposed` SHALL NOT be proposed again.

#### Scenario: A request is open
- **WHEN** a class past the threshold has a `proposed` event as its newest **THEN** no proposal is made for it

### Requirement: A fix that does not hold goes to architecture
A class whose newest event is `accepted` SHALL NOT be proposed until an item arrives after it.
Then it SHALL be a cluster by the usual threshold, counting only items after the fix.
Its home SHALL be `architecture`, a decision record draft, where `homes` has a row for it.

#### Scenario: A fix is accepted
- **WHEN** a class's newest event is `accepted` and no item came after it **THEN** no proposal is made for it

#### Scenario: A fix does not hold
- **WHEN** three tasks recorded the class after its accepted fix **THEN** it is a cluster marked recurred
- **AND** its home is `architecture`, and items before the fix do not count

### Requirement: A rejected proposal needs twice the evidence
A class whose newest event is `rejected` SHALL be a cluster again only past twice `threshold.requests` over the items after the rejection.

#### Scenario: A proposal is rejected
- **WHEN** a class's newest event is `rejected` and three tasks recorded it since **THEN** no proposal is made
- **AND** six tasks since the rejection make it a cluster again

### Requirement: An accepted fix no item matches is named for removal
The role SHALL name each accepted fix older than `unmatchedDays` that no item matched inside those days.
It SHALL name the request that made the fix.

#### Scenario: An accepted fix matches nothing
- **WHEN** a fix was accepted 200 days ago and no item of its class came in 180 days **THEN** its request is named for removal
- **AND** a fix accepted 20 days ago, or one with an item 10 days ago, is not
