# 0390 — A release is gated by the real-work run

[← decisions](README.md) · rule: [`testing-suites`](../rules/testing-suites.md), [`stand-engines`](../../openspec/specs/stand-engines/spec.md)
· on [0389](0389-a-happy-path-regression-is-closed-by-a-stand-case.md), [0299](0299-an-emulated-real-work-run-stands-beside-the-stand.md)

## Status

Accepted 2026-12-30 by the owner.

## Context

- On the first real-work day tasks stopped 21 times while every suite was green.
- The dry real-work run (`:stand:realWorkRun -Pdry`, decision 0389) missed every `end:` line and still exited 0: it recorded, it asserted nothing.
- A run nobody must pass gates nothing.

## Decision

- **A release is gated by the real-work run.** A red case blocks it.
- **Two tracks.** The dry track (no model: scripted session, recorded Master turn) runs on every change in the stand CI job.
  The live track (cheapest model, fewest cases) runs only before a release.
- **One case per class of defect met.** Cases are generic: example projects, `ABC-42` keys.
- **A case asserts its end line.** A miss exits non-zero naming the case and its observed status.
- **A case may ship red**, marked expected-red and naming the task that closes it. That task's commit turns it green and drops the mark.
  An expected-red case that passes fails the run, so no mark outlives its fix.
- **The dry result is recorded per commit sha.**

## Rejected

- A recorded run read by a human: the first real-work day showed nobody reads it.
- A live track on every change: tokens per change for what the dry track proves.
- Cases added only once green: the defect would have no case until its fix, and a regression test written after the fix proves nothing.

## Reopen when

- The dry track stays green on a release whose first real-work day stops tasks:
  the class of defect has no dry case, or the dry session cannot play it.
