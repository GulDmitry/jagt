# 0300 — A status predicate is a read on the status enum

[← decisions](README.md) · on [0176](0176-every-kind-has-a-ceiling.md), [0144](0144-what-was-told-once-is-one-ledger-written-by-the-reducer.md)

## Status

Accepted 2026-12-22. Raises `status-literals-outside-flow` from 20 to 24 (0176 asks a record for a raise).

## Context

- The row exempted all of `core/**`, so `task/` and `protocol/` compared statuses unseen: 12 comparisons.
- Narrowed to `**/flow/**,stand/**`, the row sees them. `task/` may not import `flow/` (`RingsFitness`: flow, port and task form a cycle).
- A status predicate reads the status; it decides no move. `flow/` alone decides.

## Decision

- `TaskStatus` holds the predicates, each comparing `this` with no `TaskStatus.X` literal; `task/` calls them.
- `flow/StageStatuses` keeps what is flow's own and delegates the shared ones: no second copy of a predicate.
- `protocol/` asks `StageStatuses`, which also takes a status the wire may not name (null reads false).
- Four literals remain in `core` because they pass or build a status: `reached(DEPLOYED)` in `FinishedTask`, `CostPerAcceptedTask`
  and `DeployedCost`, and `.status(NEW)` in `Standing`. With the 20 in `usecase`, the row is 24 and stays a ratchet.

## Rejected

- Predicates only in `StageStatuses`: `task/` would import `flow/` and close the cycle.
- Exempting `core/**` again: the 12 comparisons stay uncounted.

## Reopen when

- A caller of `reached(TaskStatus.X)` gets a named predicate, or `usecase` moves its 20 behind predicates.
