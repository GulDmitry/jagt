## Why

A class's standing after a proposal comes from the host's word on its request. The role must read it and record it.

## What Changes

- Each tick the role reads the request of every class whose newest event is a proposal: merged records `accepted`, closed unmerged `rejected`.
- The read is the code host's existing request read; no new port.
- The request itself, the replay proof and the writer of `proposed` stay with the next step.

## Capabilities

### Modified Capabilities
- `refine`: settling of proposed requests.

## Impact

`job/refine`, `job/refine/proposal`. No write to the host.
