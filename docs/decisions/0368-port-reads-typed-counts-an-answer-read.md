# 0368 — `port-reads-typed` counts a port read answering an Answer

[← decisions](README.md) · spec: [`principles`](../../openspec/specs/principles/spec.md) · on
[0361](0361-a-port-read-answers-a-reading.md), [0285](0285-a-guarantee-has-one-gate.md)

## Status

Proposed 2026-12-26 for register row P15, awaiting the owner's acceptance.

## Context

- `port-reads-typed` (0361) counted a port read answering an `Optional`, a boolean or a collection; 20 stood.
- A code host, tracker or assistant read answers `Answer`: empty facts for a failed read and for nothing there alike, so a ratchet
  that skips it cannot fall as those reads become a `Reading`.

## Decision

- **The row counts a `port..` method answering `Answer`** too, but a write (`closeRequest`, `labelRequest`, `openRequest`, `retryFailed`,
  `post`, `write`) and the ports of a model's judgement (`RoutingAssistant`, `CommandAssistant`, `CheckerReader`, `RoundReviewer`),
  which the class lists beside its other non-reads.
- **The ratchet rises from 20 to 36**, the count of the reads made visible, and falls to 0 as each seam answers a `Reading`.
- `SubscriptionUsage.Answer` stays uncounted: a sealed read, no subscription, unreadable answer is already typed.

## Rejected

- Counting every `Answer`: a write has no fact to read and a model's judgement is no outside source.

## Reopen when

- A write or a judgement answers a fact a caller reads as a source's.
