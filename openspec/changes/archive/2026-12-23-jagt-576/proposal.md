## Why

Focus, diff, supervise and restart were offered on a host lacking the piece they need and answered with a refusal sentence.

## What Changes

- `TerminalDriver`, `EditorDriver` and `Supervisor` answer `present()`; the `No*` drivers answer false.
- Focus, diff, supervise and restart are not offered where their piece is absent; the board renders only what `/api/tasks` offers.
- `terminal: none` says in its startup note that focus is not offered, naming the key.
