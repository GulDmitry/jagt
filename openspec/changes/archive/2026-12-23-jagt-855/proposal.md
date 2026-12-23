## Why

Six classes of `job/codereview` each decided "this diff was read", "this draft is owed" and "this note was posted" from their own copy of one mutable ledger row. That class of defect took 16 fixes in 30 days: a change read twice, a note posted twice, a draft held after its thread resolved, a ship before the read, a failed read paid again on every poll.

## What Changes

- `ReviewLedger` is one append-only file of entries per request; `CodeReviewPanel` alone appends, the row `ledger-single-writer` holds it.
- Read, owed and ship-may-go are derived from the entries; the ship hold of a task's own change reads the same value (`ShipReadiness`).
- A note whose key the ledger holds is refused; a failed read is paid once per diff key.
- Rows of the earlier `code-review.json` read as entries.

See decision 0311.
