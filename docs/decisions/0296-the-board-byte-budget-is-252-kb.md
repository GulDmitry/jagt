# 0296 — The board's byte budget is 252 KB

[← decisions](README.md) · rule: [`board`](../../openspec/specs/board/spec.md)
on [0141](0141-the-boards-words-are-catalog-files.md), [0176](0176-every-kind-has-a-ceiling.md)

## Status

Accepted 2026-12-22 (JAGT-597). Replaces the 249 KB of [0284](0284-the-board-byte-budget-is-249-kb.md).

## Context

- A toast and a session log row name the task a verb acted on as a link that opens the board on it in a new tab.
  257647 B measured on 2026-12-22 the way `BoardAssetsTest` sums it, 254976 B allowed.

## Decision

Why: the behaviour stays and no code is trimmed to fit; the budget follows the measured need ([0284](0284-the-board-byte-budget-is-249-kb.md)).

- The budget is 252 KB (258048 B), asserted in `BoardAssetsTest`: 401 B above the measured weight.

## Rejected

- Cutting board code to stay under 249 KB: the owner keeps every behaviour.

## Reopen when

- The board's eager weight passes 252 KB, or a build step becomes cheaper than the bytes.
