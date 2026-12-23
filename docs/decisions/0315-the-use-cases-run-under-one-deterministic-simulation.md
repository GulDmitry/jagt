# 0315 — The use cases run under one deterministic simulation

[← decisions](README.md) · rule: [`engineering`](../../openspec/specs/engineering/spec.md) ·
on [0260](0260-one-reconciler-owns-the-progress-of-every-in-flight-step.md),
[0280](0280-a-model-checker-and-its-generators-are-test-kinds.md),
[0304](0304-a-gate-red-is-closed-in-the-commit-that-made-it.md)

## Status

Accepted 2026-12-23. Proposal 8 of the whole-project review (JAGT-850).

## Context

- The chart is checked exhaustively and has had no fix since 2026-12-10; 183 fixes were decided outside it, in a
  job, an effect or a sweep, and 136 on a fact read wrong.
- Properties exist in `flow/` and in `job/fault`: every fault schedule to depth 2 over `FakeFaultWorld`, 24 model classes.
- 55 `Fake` classes stand against 3 contract tests; 0304 gives every fake its contract.
- A defect between two jobs is found today by the stand: minutes a run, paid, and not repeatable.

## Decision

- **One simulated world runs the real use cases**: the state service, the reducer, every `BackgroundJob`, every
  capability and the report door, over a contract-held fake of every port, one virtual clock and one seeded
  scheduler. `FakeFaultWorld` grows into it; no second world is built.
- **A step is one of**: a human's press, a session's report, a host read, a fault of 0261's table, a job tick, a
  restart (the world rebuilt from its files).
- **After every step the invariants hold**: S1 to S7 (0260, 0261); the journal replays to the stored state
  ([0309](0309-task-state-has-one-writer-and-a-data-file-one-store.md)); the ledger's properties
  ([0311](0311-a-code-review-request-is-one-ledger-with-one-writer.md)); nothing told twice; no ERROR line; every
  run settles within the budget's ticks.
- **A run is its seed and its steps**: a failure prints both, and the pair replays it exactly.
- **A fixed defect that crosses two use cases is a named schedule**, RED with the fix reverted (its `Case:` trailer).
- **Hard check**, two rows, each a ratchet at today's count that only falls:
  - `jobs-outside-simulation` (`SimulatedWorldFitness`): a `BackgroundJob` or a capability the world does not build.
  - `ports-unfaked-in-simulation`: a port of `port/` the world answers with no contract-held fake.
- The simulation runs in `usecase`'s `testsFor` line, within 120 s; past it a region is projected away, never sampled:
  depth 3 (8,421 runs, 522 s on 2026-12-23) stops at depth 2, and the seeded runs mix any steps past it.
- Cost: the world's wiring, the missing fakes, six invariants; one day in four steps, the rows falling after.

## Rejected

- More stand runs: slow, paid and unrepeatable; the stand stays the check of the real seams.
- More model checking of the chart: the chart holds.
- A simulation framework of its own or a second library: jqwik generates and shrinks the schedules already.
- An effect system to make every use case pure: a rewrite of every job for what fakes and one clock give.

## Reopen when

- A defect between two use cases passes the simulation: its step kind or its invariant is missing.
- The run passes 120 s after projection.
