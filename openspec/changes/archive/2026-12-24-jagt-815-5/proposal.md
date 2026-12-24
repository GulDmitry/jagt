## Why

A class whose request is open, accepted or rejected must not be proposed as if new. The role derives each class's standing
from the events its ledger keeps and picks the proposals and the removals by it.

## What Changes

- The ledger keeps events per class: proposed, accepted, rejected.
- A class with an open request is not proposed again; an accepted one waits for a later item and then goes to the architecture home;
  a rejected one needs twice the threshold of items after the rejection.
- An accepted fix no item matched for `unmatchedDays` is named for removal.
- The request, the replay proof and the host's word on a request stay with the next step: the events have no writer yet.

## Capabilities

### Modified Capabilities
- `refine`: standing of a class, removals.

## Impact

`job/refine/proposal`, `job/refine`. No record outside the ledger.
