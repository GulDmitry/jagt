## Why

A merged or closed removal request is never read back: the ledger keeps `removal` for ever and shows the fix still standing.
The refine spec holds its 200 lines, so the requests leave it.

## What Changes

- The requests, their descriptions and their settling move to the capability `refine-requests`; `refine` keeps its sources, ledger and clusters.
- A merged removal records `removed`, a removal closed unmerged `kept`; items after each cluster as the spec says.

## Capabilities

### New Capabilities
- `refine-requests`: how a proposal and a removal become a request and how the host's word settles it.

### Modified Capabilities
- `refine`: the removal requirement keeps the naming and gains the settled removal; the requests leave.

## Impact

`job.refine`, `openspec/specs/refine`, `openspec/specs/refine-requests`, `fitness.yml` (spec-capabilities by 0349).
