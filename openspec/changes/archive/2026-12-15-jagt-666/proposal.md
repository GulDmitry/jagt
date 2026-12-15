## Why
A ready round whose request already held everything pressed nothing and left the task at `REVIEW_PENDING`; no read or job moved it again, so a green, resolved request was never deployed.

## What Changes
- A ready round whose request already holds everything puts the task back on the request's checks (`CI_POLLING`).
- Each ready verdict that presses nothing logs its cause.
- A clean sweep names an approval wait only where `deploy.requireApproval` is on.

## Impact
- `ShipDue`, `MasterShip`, `MasterVerdicts`, `ReportLandings`, `RoundOutcome`
