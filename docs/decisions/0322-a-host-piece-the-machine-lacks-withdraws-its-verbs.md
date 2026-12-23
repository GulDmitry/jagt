# 0322 — A host piece the machine lacks withdraws its verbs from the one common board

[← decisions](README.md) · rule: [`seams`](../rules/seams.md) · on [0285](0285-a-guarantee-has-one-gate.md),
[0295](0295-an-instance-shares-nothing-it-can-change-for-another.md)

## Status

Accepted with the commit landing the fitness row.

## Context

- A server has no terminal, no editor and no supervisor; a desktop with `terminal: none` has no terminal either.
- Focus, diff, supervise and restart were offered there and answered with a refusal sentence.
- The board keeps one code path for every host: a branch on the host inside it is a second board.

## Decision

- **A host port answers `present()`**: `TerminalDriver`, `EditorDriver`, `Supervisor`; the `No*` driver answers false.
- **The verb of a missing piece is not offered**: focus, diff, supervise and restart gate `offered()` or `available()` on it.
- **The chart reads the pieces as one `Facts.Host`**, so no move names a primary the chart withdrew.
- **The board renders only what `/api/tasks` offers**, and knows no host.
- **The gate is one row**: `host-port-gates` fails naming a capability or command holding a host port without it.
- `terminal: none` says in its startup note that focus is not offered, naming the key.

## Rejected

- A host flag in the board's code: a branch per host in the one surface.
- Offering the verb and refusing it: the human learns by pressing.

## Reopen when

- A fourth host piece has a verb the board offers.
