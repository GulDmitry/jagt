# 0336 — The board's byte budget is 260 KB

[← decisions](README.md) · rule: [`board`](../../openspec/specs/board/spec.md)
on [0141](0141-the-boards-words-are-catalog-files.md), [0176](0176-every-kind-has-a-ceiling.md)

## Status

Accepted 2026-12-24 (JAGT-669). Replaces the 255 KB of [0327](0327-the-board-byte-budget-is-255-kb.md).

## Context

- The Drafted review tab holds a box and a checkbox per drafted reply, one select-all and the Post selected button.
  264975 B measured on 2026-12-24 the way `BoardAssetsTest` sums it, 261120 B allowed; the base left 872 B free.
- No line of board code repeats ([`jscpd`](../../board/package.json)), no export or class is unused, and a compression pass freed 78 B.

## Decision

Why: the behaviour stays and no code is trimmed to fit; the budget follows the measured need ([0327](0327-the-board-byte-budget-is-255-kb.md)).

- The budget is 260 KB (266240 B), asserted in `BoardAssetsTest`: 1265 B above the measured weight.

## Rejected

- Cutting board behaviour or compressing further to stay under 255 KB: the owner keeps every behaviour.

## Reopen when

- The board's eager weight passes 260 KB, or a build step becomes cheaper than the bytes.
