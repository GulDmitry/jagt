## Why

A rejected class is proposed again only past twice the threshold, and the request must name the rejection; the ledger keeps no reason, so it cannot.

## What Changes

- A request closed unmerged keeps the human's last note as the reason of the `rejected` or `kept` event; a note that cannot be read leaves the class proposed for the next tick.
- A request for a class rejected before names the reason in its description.

## Capabilities

### Modified Capabilities
- `refine-requests`: the settling reads the human's reason; the description names a past rejection.

## Impact

`job.refine`, `openspec/specs/refine-requests`.
