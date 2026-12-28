## Why

A session pushed its branch, opened its request with an MCP tool and handed back naming none. jagt recorded no request,
yet the Master held the ship for `request holds everything`, and the task stood at `REVIEW_PENDING` with nothing polling.

## What Changes

- `BranchRequests` reads the host's open request from the task's branch by name, through `CodeHost.openRequestOf`.
- A hand-back naming no request links the one it finds; where the session ships, a pushed branch the host holds none
  from is refused, naming `reviewRequestUrl`.
- `UnrecordedRequests`, run by the 5-minute `merged-read` job, reads it for a pushed task at `REVIEW_PENDING` or `SHIPPING` and records it.
- `RecordedRequest`, recorded or none, is sealed: a Master cause names a request only where one is recorded.
