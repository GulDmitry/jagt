# 0282 — The board's byte budget is 245 KB

[← decisions](README.md) · rule: [`board`](../../openspec/specs/board/spec.md)
on [0141](0141-the-boards-words-are-catalog-files.md), [0176](0176-every-kind-has-a-ceiling.md)

## Status

Accepted 2026-12-13, by the owner's order (JAGT-571). Replaces the 224 KB of [0270](0270-the-style-book-is-outside-the-board-byte-budget.md);
`BoardAssetsTest` already allowed 232 KB when the lint rules landed.

## Context

- ESLint's every core rule at zero findings in `board/ui` adds named constants, small helpers and split modules:
  250502 B measured on 2026-12-13 the way `BoardAssetsTest` sums it, 237568 B allowed.

## Decision

Why: a rule stays on and no code is trimmed to fit; the budget follows the measured need ([0265](0265-the-board-byte-budget-is-241-kb.md)).

- The budget is 245 KB (250880 B), asserted in `BoardAssetsTest`: 378 B above the measured weight.

## Rejected

- Turning lint rules off or cutting board code to stay under 232 KB: the owner keeps every rule and every behaviour.

## Reopen when

- The board's eager weight passes 245 KB, or a build step becomes cheaper than the bytes.
