# 0284 — The board's byte budget is 249 KB

[← decisions](README.md) · rule: [`board`](../../openspec/specs/board/spec.md)
on [0141](0141-the-boards-words-are-catalog-files.md), [0176](0176-every-kind-has-a-ceiling.md)

## Status

Accepted 2026-12-13 (JAGT-598). Replaces the 247 KB of [0283](0283-the-board-byte-budget-is-247-kb.md).

## Context

- A red role chip's press now opens its detail in the report dialog, so a mark's error can be selected and copied.
  253999 B measured on 2026-12-13 the way `BoardAssetsTest` sums it, 252928 B allowed.

## Decision

Why: the behaviour stays and no code is trimmed to fit; the budget follows the measured need ([0283](0283-the-board-byte-budget-is-247-kb.md)).

- The budget is 249 KB (254976 B), asserted in `BoardAssetsTest`: 977 B above the measured weight.

## Rejected

- Cutting board code to stay under 247 KB: the owner keeps every behaviour.

## Reopen when

- The board's eager weight passes 249 KB, or a build step becomes cheaper than the bytes.
