## Why

`CodeHostAssistant.readMergeRequest`, `readReview` and the `RequestNotes` reads answered an `Answer`: a failed read and nothing there were both an empty `Optional` (decision 0376, row `port-reads-typed`).

## What Changes

- The two assistant reads answer `Billed`: read, refused where the host rejected the credential, unreadable otherwise.
- The four free note reads answer `Billed` costing nothing, so the host's failure sentence travels with the reading.
- Every caller keeps its behaviour. Two callers took an unreadable read as nothing there, and still do: `ReviewSignalsJob` does not end a request whose change it cannot read, and `LedgerShipReadiness` counts no thread of a request whose notes it cannot read.
- `port-reads-typed` falls from 15 to 9.
