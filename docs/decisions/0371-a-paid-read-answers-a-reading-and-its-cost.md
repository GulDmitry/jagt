# 0371 — A paid read answers a Reading and its cost

[← decisions](README.md) · spec: [`principles`](../../openspec/specs/principles/spec.md) · on
[0361](0361-a-port-read-answers-a-reading.md), [0368](0368-port-reads-typed-counts-an-answer-read.md)

## Status

Proposed 2026-12-26 for register row P15, awaiting the owner's acceptance.

## Context

- The tracker reads are a model's calls: each costs tokens, and the caller charges the task, so the answer carries `TokenUsage`.
- `Reading` (0361) holds the outcome of a read, never its cost.
- `Answer` holds both but answers empty for a failed read and for nothing there alike.

## Decision

- **`Billed<T>`** (`task/observe`, beside `Reading`) is a `Reading<T>`, the call's `TokenUsage`,
  the read's failure sentence and the count of refused calls.
- **One adapter-side mapping**, `TrackerReads.billed`: facts `Read`, a credential rejection `Refused`, any other failure or no answer
  `Unreadable(FAILED)`; `TrackerReads.copied` answers `Gone` for an item holding no text.
- `findCandidates`, `readTicketText` and both `readTicket` overloads answer `Billed`; `port-reads-typed` falls 30 to 26.
- **`PaidAnswer`** (`task/observe`) is what `Answer` and `Billed` share, so `PaidRead` retries and sums the spend over either.

## Rejected

- A `Reading` carrying usage: the other readings (code host, transcript) cost nothing.
- Returning `Answer` with a `Reading` beside it: two answers for one read.

## Reopen when

- A read answering `Billed` is read by a caller that cannot tell a refused credential from a failed read.
