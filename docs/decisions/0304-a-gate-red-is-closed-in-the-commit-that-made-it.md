# 0304 — A gate red is closed in the commit that made it, and a fake has its contract

[← decisions](README.md) · rule: [`engineering`](../../openspec/specs/engineering/spec.md) · on [0162](0162-a-check-holds-for-all-code.md),
[0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-22. Its first decision line is replaced by [0354](0354-the-test-selection-is-derived-from-the-build-and-the-tests.md).

## Context

- The defect record of 2026-10-01..2026-12-22 (register P12) has 241 fixes in layer (e), test, build and tooling.
- That layer holds steady at 24 to 34 fixes a fortnight.
- At least 7 "again" fixes were a red one commit left for the next.
- `testsFor` missed PMD, `boardTest` and root rule tests in 3 fixes: its selection lived in hand lists beside the rows that govern the same files.
- 50 `Fake` classes stand against 3 contract tests; a fake drifts from its real adapter unseen.

## Decision

- `testsFor` derives the fitness blocks to run from each `fitness.yml` row's globs.
  A changed file a row covers names that row's block; a hand list is never added.
- Every `Fake*` of a `port/` interface runs the abstract contract test its real adapter runs; a row ratchets the count
  of uncovered fakes, falling only. A fake of a listener, command or test-only interface has no real adapter to share a contract with.
- One virtual clock is the only `Clock` in test wiring; a row ratchets the count of others, falling only.
- Every CI step has a local twin in `scripts/ci-local.sh`; a row ratchets the count of steps without one, falling only.
- Each part lands as its own task; this record is the first.

## Rejected

- A reviewer step that reads the gate's output: a person re-reads what a row can check.
- A second hand list in `testsFor` for the three missed checks: the next row would miss it again.

## Reopen when

- Layer (e) holds above 24 fixes a fortnight three fortnights after all four parts stand.
