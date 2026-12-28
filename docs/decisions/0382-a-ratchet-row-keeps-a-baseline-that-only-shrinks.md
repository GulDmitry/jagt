# 0382 — A ratchet row keeps a baseline of its items, and the baseline only shrinks

[← decisions](README.md) · rule: [`fitness`](../../openspec/specs/fitness/spec.md) · on
[0176](0176-every-kind-has-a-ceiling.md), [0307](0307-a-package-or-class-cycle-is-read-from-source-edges.md),
[0285](0285-a-guarantee-has-one-gate.md), [0162](0162-a-check-holds-for-all-code.md)

## Status

Accepted 2026-12-27.

## Context

- A ratchet row counts: a change that removes one finding and adds another passes at the same count.
- Measured 2026-12-27: the `package-cycles` group set changed in 14 of 49 sampled commits at an unchanged count.
- ArchUnit's `FreezingArchRule` already stores item keys per rule in `src/test/resources/archunit/` and fails on a new one.
- A read of the merge base needs git inside a test, and an added finding shows nowhere in the diff.

## Decision

- A counted `max` row holding `baseline: true` reads its item keys from `fitness-baselines/<id>.txt` beside `fitness.yml`, one key a line.
- The row fails naming each measured item the file lacks (introduced) and each listed key no longer measured (resolved: its line is deleted).
- So the file only shrinks. The count `max` stays and ratchets as before; a raise still needs its decision (`fitnessRaises`).
- A key is a stable identity, never `file:line`: a class, member, package, file path or id. A cycle's key is its sorted member names.
- A missing file, a blank line, a repeated line, or a baseline on a row that is not a counted `max` row measured by an engine fails the load.
- 36 rows carry a baseline on 2026-12-27, from the tree as it stood.
- Rows staying count-only, each with its why:

| why | rows |
|-----|------|
| key is `file:line` | `silent-catches`, `catch-defaults`, `record-writes-typed` |
| key holds source text | `default-arms`, `first-of-unordered-map`, `config-file-existence`, `json-mapper-built-inline`, `patterns-outside-readers`, `status-literals-outside-flow`, `sleep-in-main`, `dependency-lines-in-build-gradle`, `design-rule-unmeasured` |
| key is prose | `unpinned-scenarios`, `master-rules-are-fields`, `role-rules-are-fields`, `session-rules-are-fields` |
| one key repeats | `gradle-modules`, `thread-starts`, `log-key-outside-vocabulary`, `board-timers`, `css-keyframes` |
| a build tool measures it | `families-per-class`, `contexts-test`, `contexts-board-test`, `contexts-e2e-test` |

## Rejected

- Reading the merge base: git inside a test, and a shallow clone has none.
- A baseline of `file:line` keys: a moved line is a new item, so every edit above one fails the build.
- One baseline file for all rows: every branch touching any row conflicts on it.

## Reopen when

- A count-only row gains a stable key: it takes a baseline in the commit that adds the key.
