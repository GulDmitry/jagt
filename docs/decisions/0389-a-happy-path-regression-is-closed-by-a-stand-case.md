# 0389 — A happy-path regression is closed by a stand case

[← decisions](README.md) · rule: [`testing`](../rules/testing.md), [defect investigation](../defect-investigation.md)
· on [0351](0351-a-task-writes-its-failure-cases-before-its-code.md), [0304](0304-a-gate-red-is-closed-in-the-commit-that-made-it.md)

## Status

Accepted 2026-12-29 by the owner.

## Context

- Most bugs filed on 2026-12-29 were regressions on the happy path: a ship refused after a repeated review round, a reply
  posted twice by the board and then by the ship, a hand-back refused in a repository lacking the ticket's base.
- Each part had green unit tests; the flow broke where two correct parts met. A unit test pins a code site, not a composition.

## Decision

- **Every bug carries `Path:` and `Stand:` before it is created**; `arch-review-before-board.sh` refuses one missing either.
- **`Path:` names what broke**: `happy regression — <flow>`, `happy — <flow>`, `error — <path>` or `edge — <path>` (display only,
  the flow runs).
- **`Stand:` names the sphere testing it**: `yes — <the stand case it adds>` or `no — <the suite and test that pin it>`.
- **A happy path is `Stand: yes`, refused otherwise**: its case is a model-free real-work step (`:stand:realWorkRun -Pdry`), so it
  costs no tokens and runs every release; a model's turn in it is a recorded reply.
- **`no` only for an error or edge path one suite owns whole**: a layout (`boardTest`), an adapter call, a refused press.
- **The unit test stays**: the regression test at the code site, verified RED, as before; the stand case is added beside it.
- **A task runs only its own stand case** (`-Pcase=<id>`), verified RED without the fix; the whole dry run runs only on the release.

## Rejected

- A unit test alone for a happy-path defect: the parts it pins were already green when the flow broke.
- A live stand case: tokens per run for what a scripted session proves.

## Reopen when

- The dry real-work run cannot express a flow a `yes` names: that case gets a live scenario, or the run grows the step.
