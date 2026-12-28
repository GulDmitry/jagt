## Why

A session handed back REVIEW_PENDING with no outcome while no repository held work and no request was open. The card said review and ship, the Master pressed ship, ship found nothing to send, and the task stalled with nothing on the board saying why.

## What Changes

- A hand-back with nothing to ship is measured as NO_CHANGES, whatever the session said.
- A no_changes claim over a commit its target lacks stays a round with a diff.
- With NO_CHANGES and no request, ship is not legal; the act is close the task.
- A Master press whose outcome is NOTHING counts as refused and is logged.

## Capabilities

### New Capabilities

### Modified Capabilities

- `review`: a hand-back with nothing to ship is measured.
- `master`: a press ending in NOTHING is refused.
