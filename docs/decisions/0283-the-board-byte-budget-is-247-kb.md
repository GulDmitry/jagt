# 0283 — The board's byte budget is 247 KB

[← decisions](README.md) · rule: [`board`](../../openspec/specs/board/spec.md)
on [0141](0141-the-boards-words-are-catalog-files.md), [0176](0176-every-kind-has-a-ceiling.md)

## Status

Accepted 2026-12-13, by the owner's order (JAGT-571). Replaces the 245 KB of [0282](0282-the-board-byte-budget-is-245-kb.md).

## Context

- The strict-null fixes of `board/components` and the unreachable-arm removals of `board/ui` add type casts:
  251822 B measured on 2026-12-13 the way `BoardAssetsTest` sums it, 250880 B allowed.

## Decision

Why: a rule stays on and no code is trimmed to fit; the budget follows the measured need ([0282](0282-the-board-byte-budget-is-245-kb.md)).

- The budget is 247 KB (252928 B), asserted in `BoardAssetsTest`: 1106 B above the measured weight.

## Rejected

- Turning type checks off or cutting board code to stay under 245 KB: the owner keeps every rule and every behaviour.

## Reopen when

- The board's eager weight passes 247 KB, or a build step becomes cheaper than the bytes.
