## Why

A message the human typed while the session worked never reached the Master's `<human_said>`, nor did a ticket comment
widening the scope, so the Master ordered matching work reverted and the session discarded it.

## What Changes

- The transcript reader counts a message queued mid-turn by the human as the human's words.
- The Master leaves a human quote it cannot read to the human, and reads the ticket's text fresh as the scope.
- A session saves uncommitted work as a patch before reverting it.
