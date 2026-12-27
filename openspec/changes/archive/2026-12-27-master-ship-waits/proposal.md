## Why

The Master's `ship` on a task at `VERIFYING` relays the session before the project's verification run passed.

## What Changes

- `FlowRules` declines the Master's `ship` at `VERIFYING`, naming the verification run; no other status or origin is affected.
- A human's `ship` at any status stays allowed; every other session or job adapts to it and never undoes it.
- `MasterShipVerificationProperties` checks every status and every origin.
- Requirement `In act the Master moves for you` of `master` states it.
