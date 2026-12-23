## Why

The ledger derives a draft owed from the open threads of the host, but the ship hold passed an empty set, so an owed draft never held a ship. The Master's pre-ship check also read the hold through a copy in `RoundQuotes`.

## What Changes

- `LedgerShipReadiness` answers `ShipReadiness`: the task's own change is read, and no request the task holds owes a draft on a thread the host shows open.
- The host is asked only for a request whose ledger holds an unanswered draft; a failed listing holds nothing.
- `MasterPanel` reads `UnansweredFindings` itself; the copy in `RoundQuotes` is removed.

See decision 0311.
