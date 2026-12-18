# 0274 — A stop has one lift verb

[← decisions](README.md) · supersedes: [0152](0152-a-stop-lifts-on-the-next-model-tier.md)
· rule: [`task-stops`](../../openspec/specs/task-stops/spec.md)

## Status

Accepted 2026-11-30 by the owner's order: one lift button.

The ladder's shape is superseded in part by [0288](0288-a-tier-is-a-rung-of-cli-model-and-effort.md).

## Context

- 0152 gave a stopped card `lift` and `escalate`: two controls for one question, against AGENTS.md "Never two controls for one question".
- The Master answered `escalate:` beside `lift:` with the same split.

## Decision

- `lift` is the only lift verb; `escalate`, its capability, its `MasterMove` and the Master's `escalate:` answer are gone.
- A lift on an UNCHANGED_FAILURE stop starts the session on the next model of `agent.tiers`, the work carried over, while one stands above.
- Any other stop, and the last tier, lift on the session's own tier as before; the rung is never sticky.
- The rule reads the stop's trigger, never a model's judgement: one lift of a failure that repeats is the evidence a heavier model is wanted.
- The Master's `lift` is the same verb and spends its one lift as before.

## Rejected

- Escalating on every stop that ends on a lift: a stop that is no repeat has not shown the model too weak.
- A setting choosing the tier per press: a second control for the same question.

## Reopen when

- A store shows ROUNDS, SHIPS or STALLED stops that a lift on a heavier model ends more often than one on the same model.
