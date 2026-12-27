## Why

The ledger of a task's own change, keyed `tree:<task>`, was listed with the requests, so `ReviewSignalsJob` asked the host for notes at an address no host holds. It logged `review signals unread` every 10 minutes for that task, as long as its file stood.

## What Changes

- `ReviewLedger.requests()` lists no ledger of a task's own change; `request(key)` still reads one.
- The `code-review` requirement `A task's own change is no request` states it.
