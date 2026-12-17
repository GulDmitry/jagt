# 0285 — A guarantee has one gate

[← decisions](README.md) · rule: [`AGENTS.md`](../../AGENTS.md#first-priority) · on [0162](0162-a-check-holds-for-all-code.md)

## Status

Accepted 2026-12-17.

## Context

- A request opened on the wrong base was answered with three gates: the plan, the ship relay and a push hook.
- Each extra gate is a second home for one guarantee: it drifts, costs tokens on every run and hides which gate holds.
- A prompt duty is no gate: a model skips it.

## Decision

- A guarantee is enforced once, at the one point every path to its harm crosses.
- That gate is deterministic code, never a prompt duty alone.
- A design names that point and shows every path crosses it before it names the gate.
- A second gate only by a decision record proving the first cannot see the harm.

## Rejected

- A gate per layer or per path: several homes for one guarantee.

## Reopen when

- A harm has no single point every path crosses.
