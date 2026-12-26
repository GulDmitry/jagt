# 0378 — A Master's reaction to a standing verdict is one pure function

[← decisions](README.md) · spec: [`master`](../../openspec/specs/master/spec.md#requirement-in-act-the-master-moves-for-you) · on
[0262](0262-the-model-check-finds-cycles-with-jgrapht.md),
[0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-26 for register row P22.

## Context

- 10 Master-verdict fixes in 30 days in `job/verdict` (checked 2026-12-26): families E 3, H 3, D 2, two unmapped.
- Four classes each re-derive who may act and re-run on the same verdict every tick:

| class | what it re-derives today |
|-------|--------------------------|
| `MasterVerdicts` | the verdict kind, plan or round, the `ship` right, which mark settles the round |
| `MasterPlanVerdicts` | the round settled, the plan right and the human-kept plan gate, leave or approve |
| `MasterAnswerJob` | who answers (permission, no text, repository, closed plan gate), the runaway ceiling, asked once |
| `MasterReviewJob` | which statuses the Master reads, judged, stopped, a question the answer job owns, plan or round |

## Decision

- **One total function decides**: `react(verdictKind, stage, holder, standing)` returns a sealed `Reaction`:
  `Press`, `Return`, `LeaveToHuman(cause)`, `Ask`, `Wait`. Its inputs are its arguments: it reads no state, clock or config.
- **The four classes execute and log it and decide nothing**: no test of a right, a gate, a status or a settled mark outside `react`.
- **An unreadable verdict is `LeaveToHuman`**, never a move of status.
- Hard checks, model-checked with the 0262 checker as `ReviewLedgerProperties` uses it:
  - `standing-verdict-acts-at-most-once-per-round`
  - `human-kept-gate-is-never-pressed-by-master`
  - `unreadable-verdict-moves-no-status`
- Fitness row `master-reaction-single-table`, max 0, counts a Master verdict decision outside `react`.

## Rejected

- A guard per job: four copies of one rule, each fixed alone (0285).
- A table in `jagt.yml`: the rule is jagt's; the human's keys are only its inputs.

## Reopen when

- A Master-verdict fix lands in `job/verdict` after the function holds.
- A verdict kind or a stage enters the flow that `react` lacks.
