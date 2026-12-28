## Why

A card at `REVIEW_PENDING` whose round the Master had read `ready` turned the human's move: a read round turned the Master's profile off,
though it still held the ship. The board asked the human to ship while the Master was the one to press it.

## What Changes

- `Arbiter.Profile.at` keeps the Master's rights after a round read where it holds the move the round leads to: the ship, or the plan's approval.
- The reconcile tick reads the same rule from its stored facts (`RoundLead`), so its holder agrees with the board's.
- Requirement `In act the Master moves for you` of `master` states whose card a read round is.
