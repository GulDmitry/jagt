# 0358 — A spec over its page budget splits by topic

[← decisions](README.md) · rule: [`engineering`](../../openspec/specs/engineering/spec.md) · on
[0354](0354-the-test-selection-is-derived-from-the-build-and-the-tests.md), [0162](0162-a-check-holds-for-all-code.md)

## Status

Accepted 2026-12-25, owner-decided.

## Context

- `startup` held 212 and `engineering` 204 non-blank lines; `page-lines` allows 200.

## Decision

- **The `jagt.yml` key requirements of `startup` become the capability `config-keys`**; the board-test isolation requirement of
  `engineering` becomes `board-test`. Requirements and scenarios move verbatim; only the scenario markers change their capability.
- **The test gates of `engineering` (standard, time limit, coverage floor, mutants) become `test-gates`**: the board-test move left
  `engineering` at 226 lines.
- **`spec-capabilities` rises 63 to 66**, one for each new capability.

## Rejected

- Raising `page-lines`: the budget only falls.

## Reopen when

- A split spec passes 200 lines again.
