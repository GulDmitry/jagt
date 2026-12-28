# 0388 — The virtual clock is a test fixture of `core`

[← decisions](README.md) · rule: [`testing`](../rules/testing.md)
· on [0304](0304-a-gate-red-is-closed-in-the-commit-that-made-it.md), [0162](0162-a-check-holds-for-all-code.md)

## Status

Accepted 2026-12-28 unasked, for register row P12: a budget a task needs is raised by a record.

## Context

- `virtual-clock` asks every test class to take `FakeClock`; its home was `usecase`'s test fixtures, which `core` cannot see.
- Nine `core` test classes built a `Clock` of their own for that reason.

## Decision

- **`FakeClock` lives in `core`'s test fixtures**, package unchanged.
- **`usecase`'s fixtures expose them** (`testFixturesApi`), so every module that took the clock still does.
- **`source-sets` rises 30 to 31** for `core/testFixtures`, its baseline with it.
- **`dependency-lines-in-build-gradle` rises 104 to 108**: the fixtures' version platform, `jspecify`, the `testFixturesApi` line
  and the root project's `testFixtures(project(':core'))`, one dependency per line.
- **The nine `core` classes leave `virtual-clock`**, 41 to 32.
- **Fixture jars are not main code**: `MainClasses` skips them, so no main-code rule scans `FakeClock`.

## Rejected

- A second `FakeClock` in `core`'s tests: two sources of one fake.
- Leaving the nine on `Clock.fixed`: the row would stay at its count for good.

## Reopen when

- `core` holds no test that needs a clock: the fixture moves back.
