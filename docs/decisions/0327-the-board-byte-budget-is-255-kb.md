# 0327 — The board's byte budget is 255 KB

[← decisions](README.md) · rule: [`board`](../../openspec/specs/board/spec.md)
on [0141](0141-the-boards-words-are-catalog-files.md), [0176](0176-every-kind-has-a-ceiling.md)

## Status

Accepted 2026-12-24 (JAGT-624). Replaces the 252 KB of [0296](0296-the-board-byte-budget-is-252-kb.md).

## Context

- The message line stands under a question, the session's options stand as chips and a commit sha shows nine characters.
  260854 B measured on 2026-12-24 the way `BoardAssetsTest` sums it, 258048 B allowed; the release before it left 650 B free.
- No line of board code repeats ([`jscpd`](../../board/package.json)), and its JSDoc types are what `tsc` reads.

## Decision

Why: the behaviour stays and no code is trimmed to fit; the budget follows the measured need ([0296](0296-the-board-byte-budget-is-252-kb.md)).

- The budget is 255 KB (261120 B), asserted in `BoardAssetsTest`: 266 B above the measured weight.

## Rejected

- Cutting board code to stay under 252 KB: the owner keeps every behaviour.

## Reopen when

- The board's eager weight passes 255 KB, or a build step becomes cheaper than the bytes.
