# 0302 — A class fixed in many families is a wide state holder and splits

[← decisions](README.md) · rule: [`testing-suites`](../rules/testing-suites.md#hot-spots) ·
kind: [`ARCHITECTURE.md`](../../ARCHITECTURE.md#the-kinds) ·
on [0251](0251-the-classes-the-fixes-return-to-are-named-at-every-release.md),
[0260](0260-one-reconciler-owns-the-progress-of-every-in-flight-step.md)

## Status

Accepted 2026-12-23. Proposal P10 of the defect-record investigation (JAGT-823).
Amended by [0392](0392-families-per-class-starts-at-the-count-its-corrected-read-measures.md): the number the row starts at.

## Context

- Fix commits with a `Defect-family` trailer other than `L`, `release`, 2026-10-01 to 2026-12-22.
- 108 classes with 5 or more fixes hold 964 of 2034 class-fixes (47 %).
- 31 of the 43 classes over 200 lines were fixed again.
- `TaskState` took 33 fixes in 8 families: every region of a task writes through it, so a fix in one region touches the
  holder of all.
- `hotSpots` ([0251](0251-the-classes-the-fixes-return-to-are-named-at-every-release.md)) counts fixes per class, not the
  families they span; a class fixed in many families does many jobs.

## Decision

- **A class past N defect families in 30 days fails a ratchet.** The row `families-per-class` of `fitness.yml` reads the
  same history as `hotSpots` and counts the distinct families other than `L` per main class.
- **The threshold starts at today's worst value and only falls**: a lower value fails asking to lower it.
- **`TaskState` splits into per-region fact records**, each owned by a `task.*` sub-package, one region per step, each
  step green alone. The plan is JAGT-823 step S3.
- The state holder keeps no region's rule: a region's facts, their writers and their tests move together.

## Rejected

- A raise of `hotSpots.max` alone: it counts fixes, so ten fixes of one family and of eight families read the same.
- A split of `TaskState` by line count: it keeps the families under one roof
  ([0279](0279-design-shapes-the-code-checks-only-gate-it.md)).
- A per-class suppression list: a suppressed class is the one that needs the cut.

## Reopen when

- The ratchet floor stays flat for a release while its class keeps taking fixes, or a class splits and its families
  reappear one level down.
